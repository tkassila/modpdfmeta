package com.metait.modpdfmeta.service;

import com.metait.modpdfmeta.model.DocumentMetadata;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Calibre-kirjakansioiden metadata.opf-tiedostojen luku- ja vertailupalvelu.
 */
public class CalibreMetadataService {

    private static final String DC_NS = "http://purl.org/dc/elements/1.1/";
    private static final String OPF_NS = "http://www.idpf.org/2007/opf";
    private static final Pattern YEAR_PATTERN = Pattern.compile("\\b(1[5-9]\\d\\d|20\\d\\d|21\\d\\d)\\b");
    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<[^>]+>");

    private static final Map<String, String> ISO3_TO_ISO2 = new HashMap<>();
    static {
        ISO3_TO_ISO2.put("fin", "fi");
        ISO3_TO_ISO2.put("eng", "en");
        ISO3_TO_ISO2.put("swe", "sv");
        ISO3_TO_ISO2.put("deu", "de");
        ISO3_TO_ISO2.put("ger", "de");
        ISO3_TO_ISO2.put("fra", "fr");
        ISO3_TO_ISO2.put("fre", "fr");
        ISO3_TO_ISO2.put("spa", "es");
        ISO3_TO_ISO2.put("ita", "it");
        ISO3_TO_ISO2.put("est", "et");
        ISO3_TO_ISO2.put("rus", "ru");
        ISO3_TO_ISO2.put("nor", "no");
        ISO3_TO_ISO2.put("nob", "nb");
        ISO3_TO_ISO2.put("nno", "nn");
        ISO3_TO_ISO2.put("dan", "da");
        ISO3_TO_ISO2.put("nld", "nl");
        ISO3_TO_ISO2.put("dut", "nl");
        ISO3_TO_ISO2.put("pol", "pl");
        ISO3_TO_ISO2.put("por", "pt");
        ISO3_TO_ISO2.put("ces", "cs");
        ISO3_TO_ISO2.put("cze", "cs");
        ISO3_TO_ISO2.put("hun", "hu");
        ISO3_TO_ISO2.put("jpn", "ja");
        ISO3_TO_ISO2.put("zho", "zh");
        ISO3_TO_ISO2.put("chi", "zh");
        ISO3_TO_ISO2.put("kor", "ko");
        ISO3_TO_ISO2.put("lat", "la");
        ISO3_TO_ISO2.put("ell", "el");
        ISO3_TO_ISO2.put("gre", "el");
    }

    /**
     * Lukee Calibren metadata.opf XML-tiedoston ja palauttaa tiedot DocumentMetadata-oliossa.
     */
    public DocumentMetadata lueMetatiedot(Path opfPath) throws Exception {
        DocumentMetadata meta = new DocumentMetadata();
        meta.setDetectedCharset("UTF-8 (Calibre OPF)");

        if (opfPath == null || !Files.isRegularFile(opfPath)) {
            return meta;
        }

        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        try {
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
        } catch (Exception ignored) {
        }

        DocumentBuilder builder = factory.newDocumentBuilder();
        Document doc;
        try (InputStream is = Files.newInputStream(opfPath)) {
            doc = builder.parse(is);
        }
        doc.getDocumentElement().normalize();

        // Otsikko (dc:title)
        List<Element> titleElems = etsiDcElementit(doc, "title");
        for (Element el : titleElems) {
            String val = puhdistaTeksti(el.getTextContent());
            if (!val.isEmpty()) {
                meta.setTitle(val);
                break;
            }
        }

        // Kirjailijat (dc:creator, ensisijaisesti opf:role="aut" tai ilman roolia)
        List<Element> creatorElems = etsiDcElementit(doc, "creator");
        List<String> primaryAuthors = new ArrayList<>();
        List<String> allCreators = new ArrayList<>();
        for (Element el : creatorElems) {
            String val = puhdistaTeksti(el.getTextContent());
            if (val.isEmpty()) continue;
            allCreators.add(val);
            String role = haeRoleAttribuutti(el);
            if (role.isEmpty() || role.equalsIgnoreCase("aut")) {
                primaryAuthors.add(val);
            }
        }
        List<String> authorsToUse = !primaryAuthors.isEmpty() ? primaryAuthors : allCreators;
        if (!authorsToUse.isEmpty()) {
            meta.setAuthor(String.join(", ", authorsToUse));
        }

        // Kustantaja (dc:publisher)
        List<Element> pubElems = etsiDcElementit(doc, "publisher");
        List<String> publishers = new ArrayList<>();
        for (Element el : pubElems) {
            String val = puhdistaTeksti(el.getTextContent());
            if (!val.isEmpty()) publishers.add(val);
        }
        if (!publishers.isEmpty()) {
            meta.setPublisher(String.join(", ", publishers));
        }

        // Kuvaus / Aihe (dc:description)
        List<Element> descElems = etsiDcElementit(doc, "description");
        for (Element el : descElems) {
            String raw = el.getTextContent();
            if (raw != null && !raw.trim().isEmpty()) {
                String stripped = poistaHtmlTagit(raw);
                if (!stripped.isEmpty()) {
                    meta.setSubject(stripped);
                    break;
                }
            }
        }

        // Avainsanat / tagit (dc:subject)
        List<Element> subjectElems = etsiDcElementit(doc, "subject");
        List<String> tags = new ArrayList<>();
        for (Element el : subjectElems) {
            String val = puhdistaTeksti(el.getTextContent());
            if (!val.isEmpty()) tags.add(val);
        }
        if (!tags.isEmpty()) {
            meta.setKeywords(String.join(", ", tags));
        }

        // Päiväys / julkaisuvuosi (dc:date)
        List<Element> dateElems = etsiDcElementit(doc, "date");
        for (Element el : dateElems) {
            String val = puhdistaTeksti(el.getTextContent());
            String normalizedYear = normalisoiPaivays(val);
            if (!normalizedYear.isEmpty()) {
                meta.setDate(normalizedYear);
                break;
            }
        }

        // Kieli (dc:language)
        List<Element> langElems = etsiDcElementit(doc, "language");
        for (Element el : langElems) {
            String val = normalisoiKieli(el.getTextContent());
            if (!val.isEmpty()) {
                meta.setLanguage(val);
                break;
            }
        }

        return meta;
    }

    /**
     * Vertaa Calibren metatietoja PDF:n matalan tason (raw) JA XML/XMP-metatietoihin.
     * Palauttaa true, jos Calibren sisältö eroaa jommastakummasta (raw tai xml).
     */
    public boolean eroaaPdfMetatiedoista(DocumentMetadata calibreMeta, DocumentMetadata lowMeta, DocumentMetadata xmpMeta) {
        if (calibreMeta == null) return false;
        return eroaaMetatiedoista(calibreMeta, lowMeta) || eroaaMetatiedoista(calibreMeta, xmpMeta);
    }

    /**
     * Vertaa Calibren metatietoja yksittäiseen kohdemetatietojoukkoon (esim. PDF raw, PDF XMP tai EPUB).
     * Tarkistaa kaikki Calibressa määritellyt (ei-tyhjät) kentät.
     */
    public boolean eroaaMetatiedoista(DocumentMetadata calibreMeta, DocumentMetadata targetMeta) {
        if (calibreMeta == null) return false;
        DocumentMetadata t = targetMeta != null ? targetMeta : new DocumentMetadata();

        if (kenttaEroaa(calibreMeta.getTitle(), t.getTitle())) return true;
        if (kenttaEroaa(calibreMeta.getAuthor(), t.getAuthor())) return true;
        if (kenttaEroaa(calibreMeta.getPublisher(), t.getPublisher())) return true;
        if (kenttaEroaa(calibreMeta.getSubject(), t.getSubject())) return true;
        if (kenttaEroaa(calibreMeta.getKeywords(), t.getKeywords())) return true;
        if (paivaysEroaa(calibreMeta.getDate(), t.getDate())) return true;
        if (kieliEroaa(calibreMeta.getLanguage(), t.getLanguage())) return true;

        return false;
    }

    public static boolean kenttaEroaa(String calibreVal, String targetVal) {
        String c = normalisoiTeksti(calibreVal);
        if (c.isEmpty()) return false;
        String t = normalisoiTeksti(targetVal);
        return !c.equals(t);
    }

    public static boolean paivaysEroaa(String calibreDate, String targetDate) {
        String c = normalisoiPaivays(calibreDate);
        if (c.isEmpty()) return false;
        String t = normalisoiPaivays(targetDate);
        return !c.equals(t);
    }

    public static boolean kieliEroaa(String calibreLang, String targetLang) {
        String c = normalisoiKieli(calibreLang);
        if (c.isEmpty()) return false;
        String t = normalisoiKieli(targetLang);
        return !c.equalsIgnoreCase(t);
    }

    public static String normalisoiTeksti(String s) {
        if (s == null) return "";
        return s.trim().replaceAll("\\s+", " ");
    }

    /**
     * Muuntaa Calibren päiväyksen (esim. "2021-05-10T00:00:00+00:00") 4-numeroiseksi vuodeksi.
     * Calibren tyhjä merkkipäiväys "0101-01-01..." tulkitaan tyhjäksi.
     */
    public static String normalisoiPaivays(String rawDate) {
        if (rawDate == null) return "";
        String trimmed = rawDate.trim();
        if (trimmed.isEmpty() || trimmed.startsWith("0101") || trimmed.startsWith("0001") || trimmed.startsWith("0000")) {
            return "";
        }
        Matcher m = YEAR_PATTERN.matcher(trimmed);
        if (m.find()) {
            return m.group(1);
        }
        return "";
    }

    /**
     * Normalisoi kielikoodin (esim. Calibren ISO-639-2 "fin" -> "fi", "eng" -> "en").
     * Calibren "und" (undetermined) tulkitaan tyhjäksi.
     */
    public static String normalisoiKieli(String rawLang) {
        if (rawLang == null) return "";
        String l = rawLang.trim().toLowerCase();
        if (l.isEmpty() || l.equals("und") || l.equals("x-default")) {
            return "";
        }
        int sep = l.indexOf('-');
        if (sep == -1) sep = l.indexOf('_');
        if (sep > 0) {
            l = l.substring(0, sep);
        }
        return ISO3_TO_ISO2.getOrDefault(l, l);
    }

    private List<Element> etsiDcElementit(Document doc, String localName) {
        List<Element> result = new ArrayList<>();
        NodeList nsNodes = doc.getElementsByTagNameNS(DC_NS, localName);
        for (int i = 0; i < nsNodes.getLength(); i++) {
            Node n = nsNodes.item(i);
            if (n instanceof Element el) {
                result.add(el);
            }
        }
        if (result.isEmpty()) {
            NodeList fallback = doc.getElementsByTagName("dc:" + localName);
            for (int i = 0; i < fallback.getLength(); i++) {
                Node n = fallback.item(i);
                if (n instanceof Element el) {
                    result.add(el);
                }
            }
        }
        if (result.isEmpty()) {
            NodeList bare = doc.getElementsByTagName(localName);
            for (int i = 0; i < bare.getLength(); i++) {
                Node n = bare.item(i);
                if (n instanceof Element el) {
                    result.add(el);
                }
            }
        }
        return result;
    }

    private String haeRoleAttribuutti(Element el) {
        String role = el.getAttributeNS(OPF_NS, "role");
        if (role == null || role.isEmpty()) {
            role = el.getAttribute("opf:role");
        }
        if (role == null || role.isEmpty()) {
            role = el.getAttribute("role");
        }
        return role != null ? role.trim() : "";
    }

    private String puhdistaTeksti(String text) {
        if (text == null) return "";
        return CharsetFixerService.siistiTeksti(CharsetFixerService.korjaaMojibake(text));
    }

    private String poistaHtmlTagit(String html) {
        if (html == null) return "";
        String unescaped = CharsetFixerService.puraXmlEntiteetit(html);
        String noTags = HTML_TAG_PATTERN.matcher(unescaped).replaceAll(" ");
        return puhdistaTeksti(noTags);
    }
}
