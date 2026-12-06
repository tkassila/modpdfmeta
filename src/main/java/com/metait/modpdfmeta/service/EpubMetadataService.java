package com.metait.modpdfmeta.service;

import com.metait.modpdfmeta.model.DocumentMetadata;
import nl.siegmann.epublib.domain.Author;
import nl.siegmann.epublib.domain.Book;
import nl.siegmann.epublib.domain.Metadata;
import nl.siegmann.epublib.epub.EpubReader;
import nl.siegmann.epublib.epub.EpubWriter;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * EPUB-tiedostojen metatietojen luku, merkistötarkistus ja tallennus Epublib-kirjastolla.
 */
public class EpubMetadataService {

    private static final int MAX_OPF_BYTES = 2 * 1024 * 1024;
    private static final Pattern CONTAINER_FULL_PATH = Pattern.compile("full-path\\s*=\\s*[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern XML_ENCODING_PATTERN = Pattern.compile("<\\?xml[^>]*encoding\\s*=\\s*[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern WIN1252_C1_ENTITY_PATTERN = Pattern.compile("&#(?:12[89]|1[34][0-9]|15[0-9]|x[89][0-9a-fA-F]);", Pattern.CASE_INSENSITIVE);

    public static class OpfCharsetInfo {
        private final boolean hasCharsetError;
        private final String detectedCharset;
        private final String readEncoding;

        public OpfCharsetInfo(boolean hasCharsetError, String detectedCharset, String readEncoding) {
            this.hasCharsetError = hasCharsetError;
            this.detectedCharset = detectedCharset;
            this.readEncoding = readEncoding;
        }

        public boolean hasCharsetError() { return hasCharsetError; }
        public String getDetectedCharset() { return detectedCharset; }
        public String getReadEncoding() { return readEncoding; }
    }

    /**
     * Tarkistaa nopeasti EPUB-tiedoston OPF-metatietojen merkistön (esim. Windows-1252, ISO-8859-1, virheelliset UTF-8-tavut tai Mojibake).
     */
    public boolean onkoMerkistovikaa(Path path) {
        return tarkistaOpfMerkisto(path).hasCharsetError();
    }

    /**
     * Tutkii EPUB-arkiston OPF-tiedoston (container.xml -> *.opf) merkistömäärityksen ja metatieto-osion tavut.
     */
    public OpfCharsetInfo tarkistaOpfMerkisto(Path path) {
        if (path == null) return new OpfCharsetInfo(false, "UTF-8", "UTF-8");
        File file = path.toFile();
        if (!file.exists() || !file.isFile() || file.length() == 0) {
            return new OpfCharsetInfo(false, "UTF-8", "UTF-8");
        }

        try (ZipFile zip = new ZipFile(file)) {
            ZipEntry opfEntry = etsiOpfEntry(zip);
            if (opfEntry == null) {
                return new OpfCharsetInfo(false, "UTF-8", "UTF-8");
            }

            byte[] opfBytes = lueEntryTavut(zip, opfEntry);
            if (opfBytes.length == 0) {
                return new OpfCharsetInfo(false, "UTF-8", "UTF-8");
            }

            // 1. UTF-16 BOM -tarkistus
            if (opfBytes.length >= 2 &&
                    (((opfBytes[0] & 0xFF) == 0xFE && (opfBytes[1] & 0xFF) == 0xFF) ||
                     ((opfBytes[0] & 0xFF) == 0xFF && (opfBytes[1] & 0xFF) == 0xFE))) {
                boolean isBE = (opfBytes[0] & 0xFF) == 0xFE;
                Charset utf16 = isBE ? StandardCharsets.UTF_16BE : StandardCharsets.UTF_16LE;
                String opfText = new String(opfBytes, 2, opfBytes.length - 2, utf16);
                String metaText = poimiMetadataOsa(opfText);
                if (CharsetFixerService.sisaltaaMojibakea(metaText) || WIN1252_C1_ENTITY_PATTERN.matcher(metaText).find()) {
                    return new OpfCharsetInfo(true, "WINDOWS-1252 / Mojibake", utf16.name());
                }
                return new OpfCharsetInfo(false, utf16.name(), utf16.name());
            }

            // 2. XML-otsikon encoding-määrite (<?xml version="1.0" encoding="windows-1252"?>)
            int headerLen = Math.min(opfBytes.length, 512);
            String header = new String(opfBytes, 0, headerLen, StandardCharsets.ISO_8859_1);
            String declaredEncoding = null;
            Matcher mEnc = XML_ENCODING_PATTERN.matcher(header);
            if (mEnc.find()) {
                declaredEncoding = mEnc.group(1).trim();
            }

            boolean declaredNonStandard = declaredEncoding != null && !onStandardiXmlMerkisto(declaredEncoding);
            String validDeclaredCharset = (declaredEncoding != null && onTuettuJavaMerkisto(declaredEncoding))
                    ? declaredEncoding : null;

            // 3. Tarkistetaan <metadata>...</metadata> -osion (tai koko OPF:n) raakatavut UTF-8:na
            byte[] metaBytes = poimiMetadataTavut(opfBytes);
            int offset = 0;
            if (metaBytes == opfBytes && metaBytes.length >= 3 &&
                    (metaBytes[0] & 0xFF) == 0xEF &&
                    (metaBytes[1] & 0xFF) == 0xBB &&
                    (metaBytes[2] & 0xFF) == 0xBF) {
                offset = 3;
            }

            try {
                var decoder = StandardCharsets.UTF_8.newDecoder()
                        .onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT);
                String metaText = decoder.decode(ByteBuffer.wrap(metaBytes, offset, metaBytes.length - offset)).toString();

                if (CharsetFixerService.sisaltaaMojibakea(metaText) || WIN1252_C1_ENTITY_PATTERN.matcher(metaText).find()) {
                    String label = declaredNonStandard ? declaredEncoding.toUpperCase() : "WINDOWS-1252 / Mojibake";
                    return new OpfCharsetInfo(true, label, validDeclaredCharset != null ? validDeclaredCharset : "UTF-8");
                }
            } catch (CharacterCodingException e) {
                // Raakatavut eivät ole kelvollista UTF-8:aa (esim. Windows-1252 / ISO-8859-1)
                String detected = CharsetFixerService.tunnistaYhteinenMerkisto(metaBytes);
                if (detected == null || detected.toUpperCase().contains("UTF-8")) {
                    detected = validDeclaredCharset != null ? validDeclaredCharset.toUpperCase() : "WINDOWS-1252";
                }
                String readEnc = onTuettuJavaMerkisto(detected) ? detected
                        : (validDeclaredCharset != null ? validDeclaredCharset : "windows-1252");
                return new OpfCharsetInfo(true, detected.toUpperCase(), readEnc);
            }

            if (declaredNonStandard) {
                return new OpfCharsetInfo(true, declaredEncoding.toUpperCase(),
                        validDeclaredCharset != null ? validDeclaredCharset : "windows-1252");
            }
        } catch (Throwable ignored) {
        }
        return new OpfCharsetInfo(false, "UTF-8", "UTF-8");
    }

    private ZipEntry etsiOpfEntry(ZipFile zip) {
        ZipEntry containerEntry = zip.getEntry("META-INF/container.xml");
        if (containerEntry != null) {
            try {
                byte[] containerBytes = lueEntryTavut(zip, containerEntry);
                String xml = new String(containerBytes, StandardCharsets.UTF_8);
                Matcher m = CONTAINER_FULL_PATH.matcher(xml);
                if (m.find()) {
                    String fullPath = m.group(1).trim();
                    ZipEntry found = zip.getEntry(fullPath);
                    if (found != null) return found;
                    if (fullPath.startsWith("/")) {
                        found = zip.getEntry(fullPath.substring(1));
                        if (found != null) return found;
                    }
                }
            } catch (Exception ignored) {
            }
        }

        Enumeration<? extends ZipEntry> entries = zip.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            if (!entry.isDirectory() && entry.getName().toLowerCase().endsWith(".opf")) {
                return entry;
            }
        }
        return null;
    }

    private byte[] lueEntryTavut(ZipFile zip, ZipEntry entry) throws Exception {
        try (InputStream is = zip.getInputStream(entry);
             ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int total = 0;
            int n;
            while ((n = is.read(buf)) != -1) {
                int toWrite = Math.min(n, MAX_OPF_BYTES - total);
                if (toWrite > 0) {
                    baos.write(buf, 0, toWrite);
                    total += toWrite;
                }
                if (total >= MAX_OPF_BYTES) break;
            }
            return baos.toByteArray();
        }
    }

    private byte[] poimiMetadataTavut(byte[] opfBytes) {
        String iso = new String(opfBytes, StandardCharsets.ISO_8859_1);
        String lower = iso.toLowerCase();
        int start = lower.indexOf("<metadata");
        if (start < 0) {
            start = lower.indexOf("<opf:metadata");
        }
        if (start >= 0) {
            int end = lower.indexOf("</metadata>", start);
            int endLen = "</metadata>".length();
            if (end < 0) {
                end = lower.indexOf("</opf:metadata>", start);
                endLen = "</opf:metadata>".length();
            }
            if (end > start) {
                int to = Math.min(opfBytes.length, end + endLen);
                byte[] slice = new byte[to - start];
                System.arraycopy(opfBytes, start, slice, 0, slice.length);
                return slice;
            }
        }
        return opfBytes;
    }

    private String poimiMetadataOsa(String opfText) {
        String lower = opfText.toLowerCase();
        int start = lower.indexOf("<metadata");
        if (start < 0) start = lower.indexOf("<opf:metadata");
        if (start >= 0) {
            int end = lower.indexOf("</metadata>", start);
            int endLen = "</metadata>".length();
            if (end < 0) {
                end = lower.indexOf("</opf:metadata>", start);
                endLen = "</opf:metadata>".length();
            }
            if (end > start) {
                return opfText.substring(start, Math.min(opfText.length(), end + endLen));
            }
        }
        return opfText;
    }

    private boolean onStandardiXmlMerkisto(String encoding) {
        String upper = encoding.trim().toUpperCase();
        return upper.equals("UTF-8") || upper.equals("UTF8")
                || upper.equals("UTF-16") || upper.equals("UTF-16BE") || upper.equals("UTF-16LE");
    }

    private boolean onTuettuJavaMerkisto(String encoding) {
        try {
            return encoding != null && Charset.isSupported(encoding.trim());
        } catch (Exception e) {
            return false;
        }
    }

    public DocumentMetadata lueMetatiedot(Path path) throws Exception {
        return lueMetatiedot(path, null);
    }

    /**
     * Lukee EPUB-metatiedot joko automaattisella merkistötunnistuksella tai käyttäjän pakottamalla merkistöllä.
     */
    public DocumentMetadata lueMetatiedot(Path path, String forcedCharset) throws Exception {
        boolean isForced = forcedCharset != null && !forcedCharset.isEmpty()
                && !forcedCharset.equalsIgnoreCase("Automaattinen");
        if (isForced) {
            return lueMetatiedotPakotetullaMerkistolla(path, forcedCharset);
        }

        DocumentMetadata meta = new DocumentMetadata();
        File file = path.toFile();
        OpfCharsetInfo charsetInfo = tarkistaOpfMerkisto(path);
        String readEncoding = onTuettuJavaMerkisto(charsetInfo.getReadEncoding()) ? charsetInfo.getReadEncoding() : "UTF-8";

        Book book = null;
        // Luetaan ensisijaisesti kevyellä lazy-tilalla (ei pura kuvia/HTML-sivuja muistiin)
        net.sf.jazzlib.ZipFile zipFile = null;
        try {
            zipFile = new net.sf.jazzlib.ZipFile(file);
            book = (new EpubReader()).readEpubLazy(zipFile, readEncoding);
        } catch (Throwable ignored) {
            book = null;
        } finally {
            if (zipFile != null) {
                try { zipFile.close(); } catch (Exception ignored) {}
            }
        }

        if (book == null) {
            try (FileInputStream fis = new FileInputStream(file)) {
                book = (new EpubReader()).readEpub(fis, readEncoding);
            }
        }

        boolean rawMojibake = false;
        Metadata epubMeta = book.getMetadata();
        if (epubMeta != null) {
            // Otsikko
            if (!epubMeta.getTitles().isEmpty()) {
                String rawTitle = epubMeta.getTitles().get(0);
                if (CharsetFixerService.sisaltaaMojibakea(rawTitle)) rawMojibake = true;
                meta.setTitle(CharsetFixerService.siistiTeksti(CharsetFixerService.korjaaMojibake(rawTitle)));
            }

            // Kirjailijat
            if (!epubMeta.getAuthors().isEmpty()) {
                String authors = epubMeta.getAuthors().stream()
                        .map(a -> (a.getFirstname() + " " + a.getLastname()).trim())
                        .filter(s -> !s.isEmpty())
                        .collect(Collectors.joining(", "));
                if (CharsetFixerService.sisaltaaMojibakea(authors)) rawMojibake = true;
                meta.setAuthor(CharsetFixerService.siistiTeksti(CharsetFixerService.korjaaMojibake(authors)));
            }

            // Kustantajat
            if (!epubMeta.getPublishers().isEmpty()) {
                String rawPub = String.join(", ", epubMeta.getPublishers());
                if (CharsetFixerService.sisaltaaMojibakea(rawPub)) rawMojibake = true;
                meta.setPublisher(CharsetFixerService.siistiTeksti(CharsetFixerService.korjaaMojibake(rawPub)));
            }

            // Aiheet / avainsanat
            if (!epubMeta.getSubjects().isEmpty()) {
                String rawSub = String.join(", ", epubMeta.getSubjects());
                if (CharsetFixerService.sisaltaaMojibakea(rawSub)) rawMojibake = true;
                String cleanedSub = CharsetFixerService.siistiTeksti(CharsetFixerService.korjaaMojibake(rawSub));
                meta.setKeywords(cleanedSub);
                meta.setSubject(cleanedSub);
            }

            // Kieli
            if (epubMeta.getLanguage() != null) {
                meta.setLanguage(epubMeta.getLanguage().trim().toLowerCase());
            }

            // Päivämäärä
            if (!epubMeta.getDates().isEmpty()) {
                meta.setDate(epubMeta.getDates().get(0).getValue());
            }

            if (charsetInfo.hasCharsetError()) {
                meta.setDetectedCharset(charsetInfo.getDetectedCharset() + " (EPUB OPF)");
            } else if (rawMojibake) {
                meta.setDetectedCharset("WINDOWS-1252 / Mojibake (EPUB OPF)");
            } else {
                meta.setDetectedCharset("UTF-8 (EPUB OPF)");
            }
        }
        return meta;
    }

    private DocumentMetadata lueMetatiedotPakotetullaMerkistolla(Path path, String forcedCharset) throws Exception {
        DocumentMetadata meta = new DocumentMetadata();
        Charset cs = onTuettuJavaMerkisto(forcedCharset) ? Charset.forName(forcedCharset.trim()) : StandardCharsets.UTF_8;
        try (ZipFile zip = new ZipFile(path.toFile())) {
            ZipEntry opfEntry = etsiOpfEntry(zip);
            if (opfEntry != null) {
                byte[] opfBytes = lueEntryTavut(zip, opfEntry);
                String xml = new String(opfBytes, cs);
                String metaXml = poimiMetadataOsa(xml);

                meta.setTitle(poimiXmlTagi(metaXml, "title"));
                meta.setAuthor(poimiXmlTagitYhdistettyna(metaXml, "creator"));
                meta.setPublisher(poimiXmlTagitYhdistettyna(metaXml, "publisher"));
                String subjects = poimiXmlTagitYhdistettyna(metaXml, "subject");
                meta.setKeywords(subjects);
                meta.setSubject(subjects);
                meta.setDate(poimiXmlTagi(metaXml, "date"));
                meta.setLanguage(poimiXmlTagi(metaXml, "language").toLowerCase());
            }
        }
        meta.setDetectedCharset(forcedCharset + " (EPUB OPF)");
        return meta;
    }

    private String poimiXmlTagi(String xml, String localName) {
        List<String> values = poimiXmlTagit(xml, localName);
        return values.isEmpty() ? "" : values.get(0);
    }

    private String poimiXmlTagitYhdistettyna(String xml, String localName) {
        return String.join(", ", poimiXmlTagit(xml, localName));
    }

    private List<String> poimiXmlTagit(String xml, String localName) {
        List<String> res = new ArrayList<>();
        if (xml == null || xml.isEmpty()) return res;
        Pattern p = Pattern.compile("<(?:[a-zA-Z0-9_-]+:)?" + localName + "(?:\\s[^>]*)?>([\\s\\S]*?)</(?:[a-zA-Z0-9_-]+:)?" + localName + "\\s*>", Pattern.CASE_INSENSITIVE);
        Matcher m = p.matcher(xml);
        while (m.find()) {
            String raw = m.group(1).replaceAll("<[^>]+>", " ");
            String decoded = CharsetFixerService.siistiTeksti(CharsetFixerService.korjaaMojibake(CharsetFixerService.puraXmlEntiteetit(raw)));
            if (!decoded.isEmpty()) {
                res.add(decoded);
            }
        }
        return res;
    }

    public void tallennaMetatiedot(Path path, DocumentMetadata meta) throws Exception {
        File file = path.toFile();
        OpfCharsetInfo charsetInfo = tarkistaOpfMerkisto(path);
        String readEncoding = onTuettuJavaMerkisto(charsetInfo.getReadEncoding()) ? charsetInfo.getReadEncoding() : "UTF-8";

        Book book;
        try (FileInputStream fis = new FileInputStream(file)) {
            book = (new EpubReader()).readEpub(fis, readEncoding);
        }

        Metadata epubMeta = book.getMetadata();
        if (epubMeta == null) {
            epubMeta = new Metadata();
            book.setMetadata(epubMeta);
        }

        if (meta.getTitle() != null && !meta.getTitle().isEmpty()) {
            epubMeta.setTitles(new ArrayList<>(Collections.singletonList(CharsetFixerService.poistaKontrollimerkit(meta.getTitle()))));
        }

        if (meta.getAuthor() != null && !meta.getAuthor().isEmpty()) {
            String[] authorNames = CharsetFixerService.poistaKontrollimerkit(meta.getAuthor()).split("[,;]");
            List<Author> authors = new ArrayList<>();
            for (String an : authorNames) {
                String trim = an.trim();
                if (!trim.isEmpty()) {
                    int spaceIdx = trim.lastIndexOf(' ');
                    if (spaceIdx > 0) {
                        String first = trim.substring(0, spaceIdx).trim();
                        String last = trim.substring(spaceIdx + 1).trim();
                        authors.add(new Author(first, last));
                    } else {
                        authors.add(new Author("", trim));
                    }
                }
            }
            if (!authors.isEmpty()) {
                epubMeta.setAuthors(authors);
            }
        }

        if (meta.getPublisher() != null && !meta.getPublisher().isEmpty()) {
            epubMeta.setPublishers(new ArrayList<>(Collections.singletonList(CharsetFixerService.poistaKontrollimerkit(meta.getPublisher()))));
        }

        if (meta.getKeywords() != null && !meta.getKeywords().isEmpty()) {
            String[] subs = CharsetFixerService.poistaKontrollimerkit(meta.getKeywords()).split("[,;]");
            List<String> subjects = new ArrayList<>();
            for (String s : subs) {
                String trim = s.trim();
                if (!trim.isEmpty()) subjects.add(trim);
            }
            epubMeta.setSubjects(subjects);
        }

        if (meta.getLanguage() != null && !meta.getLanguage().isEmpty()) {
            epubMeta.setLanguage(CharsetFixerService.poistaKontrollimerkit(meta.getLanguage()));
        }

        // Puhdistetaan myös mahdolliset OPF:n kuvaus- ja oikeuskenttien mojibake- / kontrollimerkit UTF-8-tallennusta varten
        if (epubMeta.getDescriptions() != null && !epubMeta.getDescriptions().isEmpty()) {
            List<String> cleanedDescs = new ArrayList<>();
            for (String d : epubMeta.getDescriptions()) {
                cleanedDescs.add(CharsetFixerService.poistaKontrollimerkit(CharsetFixerService.korjaaMojibake(d)));
            }
            epubMeta.setDescriptions(cleanedDescs);
        }
        if (epubMeta.getRights() != null && !epubMeta.getRights().isEmpty()) {
            List<String> cleanedRights = new ArrayList<>();
            for (String r : epubMeta.getRights()) {
                cleanedRights.add(CharsetFixerService.poistaKontrollimerkit(CharsetFixerService.korjaaMojibake(r)));
            }
            epubMeta.setRights(cleanedRights);
        }

        Path parent = path.getParent();
        Path tempFile = (parent != null && Files.isWritable(parent))
                ? Files.createTempFile(parent, "modpdfmeta_epub_", ".tmp")
                : Files.createTempFile("modpdfmeta_epub_", ".tmp");
        try {
            try (FileOutputStream fos = new FileOutputStream(tempFile.toFile())) {
                (new EpubWriter()).write(book, fos);
            }
            Files.move(tempFile, path, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tempFile);
        }
    }
}
