package com.metait.modpdfmeta;

import com.metait.modpdfmeta.model.DocumentMetadata;
import com.metait.modpdfmeta.service.AiMetadataExtractorService;
import com.metait.modpdfmeta.service.CharsetFixerService;
import com.metait.modpdfmeta.service.EpubMatcherService;
import com.metait.modpdfmeta.service.EpubMetadataService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.FileOutputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;

public class ServicesTest {

    @Test
    public void testKorjaaMojibake() {
        // "Ã¤" -> "ä"
        String mojibake = "TÃ¤mÃ¤ on testi";
        String korjattu = CharsetFixerService.korjaaMojibake(mojibake);
        assertEquals("Tämä on testi", korjattu);
    }

    @Test
    public void testPuraXmlEntiteetit() {
        String xml = "Kirja &amp; tekij&#228;";
        String pura = CharsetFixerService.puraXmlEntiteetit(xml);
        assertEquals("Kirja & tekijä", pura);
    }

    @Test
    public void testPaatteleKieli() {
        assertEquals("fi", CharsetFixerService.paatteleKieliTekstista("Tämä kirja on suomeksi ja kertoo tarinan"));
        assertEquals("sv", CharsetFixerService.paatteleKieliTekstista("Boken är för alla och handlar om"));
        assertEquals("en", CharsetFixerService.paatteleKieliTekstista("The story of the world and nature"));
    }

    @Test
    public void testBaseNameExtraction() {
        assertEquals("dokumentti", EpubMatcherService.getBaseName("dokumentti.pdf"));
        assertEquals("arkisto.tar", EpubMatcherService.getBaseName("arkisto.tar.gz"));
        assertEquals("tiedosto", EpubMatcherService.getBaseName("tiedosto"));
    }

    @Test
    public void testBOMDetection() {
        byte[] utf8WithBom = new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF, 'H', 'e', 'i'};
        var res = CharsetFixerService.tunnistaJaDekoodaa(utf8WithBom, null);
        assertNotNull(res);
        assertEquals("Hei", res.getText());
        assertEquals("UTF-8", res.getCharset());
    }

    @Test
    public void testDekoodaaPakotetullaMerkistolla() {
        // "ä" Windows-1252:ssä on 0xE4 (tavuna -28)
        byte[] win1252Bytes = new byte[]{(byte) 0xE4};
        String resWin = CharsetFixerService.dekoodaaPakotetullaMerkistolla(win1252Bytes, "Windows-1252");
        assertEquals("ä", resWin);

        // "ä" UTF-8:ssa on 0xC3 0xA4
        byte[] utf8Bytes = "ä".getBytes(StandardCharsets.UTF_8);
        String resUtf = CharsetFixerService.dekoodaaPakotetullaMerkistolla(utf8Bytes, "UTF-8");
        assertEquals("ä", resUtf);
    }

    @Test
    public void testAiJsonParsing() {
        String json = "{\"title\": \"Seitsemän veljestä\", \"author\": \"Aleksis Kivi\", \"publisher\": \"SKS\", \"date\": \"1870\", \"language\": \"fi\"}";
        var map = AiMetadataExtractorService.puraYksinkertainenJson(json);
        assertEquals("Seitsemän veljestä", map.get("title"));
        assertEquals("Aleksis Kivi", map.get("author"));
        assertEquals("SKS", map.get("publisher"));
        assertEquals("1870", map.get("date"));
        assertEquals("fi", map.get("language"));
    }

    @Test
    public void testGeminiResponseParsing() {
        String geminiJson = "{\n" +
                "  \"candidates\": [\n" +
                "    {\n" +
                "      \"content\": {\n" +
                "        \"parts\": [\n" +
                "          {\n" +
                "            \"text\": \"{\\\"title\\\": \\\"Sinuhe egyptiläinen\\\", \\\"author\\\": \\\"Mika Waltari\\\", \\\"publisher\\\": \\\"WSOY\\\", \\\"date\\\": \\\"1945\\\"}\"\n" +
                "          }\n" +
                "        ]\n" +
                "      }\n" +
                "    }\n" +
                "  ]\n" +
                "}";

        var map = AiMetadataExtractorService.puraGeminiResponseJson(geminiJson);
        assertEquals("Sinuhe egyptiläinen", map.get("title"));
        assertEquals("Mika Waltari", map.get("author"));
        assertEquals("WSOY", map.get("publisher"));
        assertEquals("1945", map.get("date"));
    }

    @Test
    public void testFileItemTypes() {
        com.metait.modpdfmeta.model.FileItem pdfItem = new com.metait.modpdfmeta.model.FileItem(java.nio.file.Path.of("testi.pdf"));
        assertTrue(pdfItem.isPdf());
        assertFalse(pdfItem.isEpub());
        assertFalse(pdfItem.hasCharsetError());
        assertEquals("[PDF] testi.pdf", pdfItem.toString());

        pdfItem.setHasCharsetError(true);
        assertTrue(pdfItem.hasCharsetError());

        com.metait.modpdfmeta.model.FileItem epubItem = new com.metait.modpdfmeta.model.FileItem(java.nio.file.Path.of("kirja.epub"));
        assertFalse(epubItem.isPdf());
        assertTrue(epubItem.isEpub());
        assertEquals("[EPUB] kirja.epub", epubItem.toString());

        pdfItem.setDirty(true);
        assertEquals("* [PDF] testi.pdf", pdfItem.toString());
    }

    @Test
    public void testMerkistoVikaTunnistus() {
        assertTrue(CharsetFixerService.sisaltaaMojibakea("TÃ¤mÃ¤ on tekstiÃ¤"));
        assertTrue(CharsetFixerService.sisaltaaMojibakea("Otsikko â€“ tarkenne"));
        assertFalse(CharsetFixerService.sisaltaaMojibakea("Tämä on tavallinen teksti ilman virheitä."));

        assertTrue(CharsetFixerService.onkoMerkistoVikaa("WINDOWS-1252", "Tavallinen teksti"));
        assertTrue(CharsetFixerService.onkoMerkistoVikaa("ISO-8859-1", "Tavallinen teksti"));
        assertTrue(CharsetFixerService.onkoMerkistoVikaa("UTF-8", "TÃ¤mÃ¤ teksti"));
        assertFalse(CharsetFixerService.onkoMerkistoVikaa("UTF-8", "Tämä on puhdasta UTF-8 tekstiä"));
        assertFalse(CharsetFixerService.onkoMerkistoVikaa("UTF-16BE", "Normaali UTF-16"));
    }

    @Test
    public void testI18nLanguages() {
        assertEquals("Avaa tiedosto...", com.metait.modpdfmeta.util.I18n.get("btn.open_file", com.metait.modpdfmeta.util.I18n.Language.FI));
        assertEquals("Open file...", com.metait.modpdfmeta.util.I18n.get("btn.open_file", com.metait.modpdfmeta.util.I18n.Language.EN));
        assertEquals("Öppna fil...", com.metait.modpdfmeta.util.I18n.get("btn.open_file", com.metait.modpdfmeta.util.I18n.Language.SV));
        assertEquals("Datei öffnen...", com.metait.modpdfmeta.util.I18n.get("btn.open_file", com.metait.modpdfmeta.util.I18n.Language.DE));
        assertEquals("Ouvrir fichier...", com.metait.modpdfmeta.util.I18n.get("btn.open_file", com.metait.modpdfmeta.util.I18n.Language.FR));
        assertEquals("Abrir archivo...", com.metait.modpdfmeta.util.I18n.get("btn.open_file", com.metait.modpdfmeta.util.I18n.Language.ES));

        assertEquals(com.metait.modpdfmeta.util.I18n.Language.EN, com.metait.modpdfmeta.util.I18n.Language.fromCode("en"));
        assertEquals(com.metait.modpdfmeta.util.I18n.Language.FI, com.metait.modpdfmeta.util.I18n.Language.fromCode("fi"));
        assertEquals(com.metait.modpdfmeta.util.I18n.Language.SV, com.metait.modpdfmeta.util.I18n.Language.fromCode("sv"));
        assertEquals("FI", com.metait.modpdfmeta.util.I18n.Language.FI.getDisplayLabel());
        assertEquals("Suomi", com.metait.modpdfmeta.util.I18n.Language.FI.getNativeName());
    }

    private void luoTestiEpub(Path epubPath, byte[] opfBytes) throws Exception {
        String containerXml = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<container version=\"1.0\" xmlns=\"urn:oasis:names:tc:opendocument:xmlns:container\">\n" +
                "  <rootfiles>\n" +
                "    <rootfile full-path=\"OEBPS/content.opf\" media-type=\"application/oebps-package+xml\"/>\n" +
                "  </rootfiles>\n" +
                "</container>";
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(epubPath.toFile()))) {
            zos.putNextEntry(new ZipEntry("mimetype"));
            zos.write("application/epub+zip".getBytes(StandardCharsets.US_ASCII));
            zos.closeEntry();

            zos.putNextEntry(new ZipEntry("META-INF/container.xml"));
            zos.write(containerXml.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            zos.putNextEntry(new ZipEntry("OEBPS/content.opf"));
            zos.write(opfBytes);
            zos.closeEntry();
        }
    }

    @Test
    public void testEpubMerkistovikaTunnistusJaTallennus(@TempDir Path tempDir) throws Exception {
        EpubMetadataService epubService = new EpubMetadataService();

        // 1. Puhdas UTF-8 EPUB -> ei merkistövikaa
        Path utf8Epub = tempDir.resolve("clean_utf8.epub");
        String utf8Opf = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<package xmlns=\"http://www.idpf.org/2007/opf\" version=\"2.0\">\n" +
                "  <metadata xmlns:dc=\"http://purl.org/dc/elements/1.1/\">\n" +
                "    <dc:title>Seitsemän veljestä</dc:title>\n" +
                "    <dc:creator>Aleksis Kivi</dc:creator>\n" +
                "  </metadata>\n" +
                "  <manifest/><spine/>\n" +
                "</package>";
        luoTestiEpub(utf8Epub, utf8Opf.getBytes(StandardCharsets.UTF_8));
        assertFalse(epubService.onkoMerkistovikaa(utf8Epub), "Puhtaan UTF-8 EPUBin ei pidä ilmoittaa merkistövikana");

        // 2. Windows-1252 encoding-määrite ja raakatavut -> merkistövika
        Path win1252Epub = tempDir.resolve("win1252.epub");
        String winOpf = "<?xml version=\"1.0\" encoding=\"windows-1252\"?>\n" +
                "<package xmlns=\"http://www.idpf.org/2007/opf\" version=\"2.0\">\n" +
                "  <metadata xmlns:dc=\"http://purl.org/dc/elements/1.1/\">\n" +
                "    <dc:title>Sää ja yö</dc:title>\n" +
                "    <dc:creator>Mäkinen</dc:creator>\n" +
                "  </metadata>\n" +
                "  <manifest/><spine/>\n" +
                "</package>";
        luoTestiEpub(win1252Epub, winOpf.getBytes(Charset.forName("windows-1252")));
        assertTrue(epubService.onkoMerkistovikaa(win1252Epub), "Windows-1252 EPUBin pitää näkyä merkistövikana");
        var info = epubService.tarkistaOpfMerkisto(win1252Epub);
        assertTrue(info.hasCharsetError());

        // 3. Raaka Windows-1252 ilman encoding-otsikkoa (virheelliset UTF-8-tavut) -> merkistövika + pakotettu Windows-1252 dekoodaus
        Path rawWinEpub = tempDir.resolve("raw_win1252.epub");
        String rawWinOpf = "<?xml version=\"1.0\"?>\n" +
                "<package xmlns=\"http://www.idpf.org/2007/opf\" version=\"2.0\">\n" +
                "  <metadata xmlns:dc=\"http://purl.org/dc/elements/1.1/\">\n" +
                "    <dc:title>Ääkköset ja öljy</dc:title>\n" +
                "  </metadata>\n" +
                "  <manifest/><spine/>\n" +
                "</package>";
        luoTestiEpub(rawWinEpub, rawWinOpf.getBytes(Charset.forName("windows-1252")));
        assertTrue(epubService.onkoMerkistovikaa(rawWinEpub), "Virheellisten UTF-8-tavujen EPUBissa pitää näkyä merkistövikana");
        DocumentMetadata forcedWin = epubService.lueMetatiedot(rawWinEpub, "Windows-1252");
        assertEquals("Ääkköset ja öljy", forcedWin.getTitle());
        assertTrue(forcedWin.getDetectedCharset().toUpperCase().contains("WINDOWS-1252"));

        // 4. Mojibake UTF-8 EPUB -> merkistövika, ja tallennuksen jälkeen merkistövika poistuu
        Path mojibakeEpub = tempDir.resolve("mojibake.epub");
        String mojibakeOpf = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<package xmlns=\"http://www.idpf.org/2007/opf\" version=\"2.0\">\n" +
                "  <metadata xmlns:dc=\"http://purl.org/dc/elements/1.1/\">\n" +
                "    <dc:title>TÃ¤mÃ¤ on kirja</dc:title>\n" +
                "    <dc:creator>TekijÃ¤</dc:creator>\n" +
                "  </metadata>\n" +
                "  <manifest/><spine/>\n" +
                "</package>";
        luoTestiEpub(mojibakeEpub, mojibakeOpf.getBytes(StandardCharsets.UTF_8));
        assertTrue(epubService.onkoMerkistovikaa(mojibakeEpub), "Mojibake-EPUBin pitää näkyä merkistövikana");

        DocumentMetadata luettu = epubService.lueMetatiedot(mojibakeEpub);
        assertEquals("Tämä on kirja", luettu.getTitle());
        assertEquals("Tekijä", luettu.getAuthor());

        epubService.tallennaMetatiedot(mojibakeEpub, luettu);
        assertFalse(epubService.onkoMerkistovikaa(mojibakeEpub), "Tallennuksen jälkeen EPUBin merkistövian pitää poistua");
    }
}
