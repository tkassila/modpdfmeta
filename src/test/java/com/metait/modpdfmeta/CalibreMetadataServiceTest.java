package com.metait.modpdfmeta;

import com.metait.modpdfmeta.model.DocumentMetadata;
import com.metait.modpdfmeta.model.FileItem;
import com.metait.modpdfmeta.service.CalibreMetadataService;
import com.metait.modpdfmeta.service.PdfMetadataService;
import com.metait.modpdfmeta.util.I18n;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

public class CalibreMetadataServiceTest {

    @Test
    public void testLueCalibreMetadataOpf(@TempDir Path tempDir) throws Exception {
        String opfXml = """
                <?xml version='1.0' encoding='utf-8'?>
                <package xmlns="http://www.idpf.org/2007/opf" unique-identifier="uuid_id" version="2.0">
                    <metadata xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:opf="http://www.idpf.org/2007/opf">
                        <dc:identifier opf:scheme="calibre" id="calibre_id">42</dc:identifier>
                        <dc:title>Sinuhe egyptiläinen</dc:title>
                        <dc:creator opf:file-as="Waltari, Mika" opf:role="aut">Mika Waltari</dc:creator>
                        <dc:contributor opf:file-as="calibre" opf:role="bkp">calibre (7.0.0)</dc:contributor>
                        <dc:date>1945-08-15T00:00:00+00:00</dc:date>
                        <dc:description>&lt;div&gt;&lt;p&gt;Historiallinen romaani muinaisesta Egyptistä.&lt;/p&gt;&lt;/div&gt;</dc:description>
                        <dc:publisher>WSOY</dc:publisher>
                        <dc:language>fin</dc:language>
                        <dc:subject>Historialliset romaanit</dc:subject>
                        <dc:subject>Klassikot</dc:subject>
                    </metadata>
                </package>
                """;

        Path opfPath = tempDir.resolve("metadata.opf");
        Files.writeString(opfPath, opfXml, StandardCharsets.UTF_8);

        CalibreMetadataService service = new CalibreMetadataService();
        DocumentMetadata meta = service.lueMetatiedot(opfPath);

        assertEquals("Sinuhe egyptiläinen", meta.getTitle());
        assertEquals("Mika Waltari", meta.getAuthor());
        assertEquals("WSOY", meta.getPublisher());
        assertEquals("Historiallinen romaani muinaisesta Egyptistä.", meta.getSubject());
        assertEquals("Historialliset romaanit, Klassikot", meta.getKeywords());
        assertEquals("1945", meta.getDate());
        assertEquals("fi", meta.getLanguage());
    }

    @Test
    public void testCalibreSentinelValuesIgnored(@TempDir Path tempDir) throws Exception {
        String opfXml = """
                <?xml version='1.0' encoding='utf-8'?>
                <package xmlns="http://www.idpf.org/2007/opf" version="2.0">
                    <metadata xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:opf="http://www.idpf.org/2007/opf">
                        <dc:title>Testikirja</dc:title>
                        <dc:creator opf:role="aut">Testi Tekijä</dc:creator>
                        <dc:date>0101-01-01T00:00:00+00:00</dc:date>
                        <dc:language>und</dc:language>
                    </metadata>
                </package>
                """;

        Path opfPath = tempDir.resolve("metadata.opf");
        Files.writeString(opfPath, opfXml, StandardCharsets.UTF_8);

        CalibreMetadataService service = new CalibreMetadataService();
        DocumentMetadata meta = service.lueMetatiedot(opfPath);

        assertEquals("Testikirja", meta.getTitle());
        assertEquals("Testi Tekijä", meta.getAuthor());
        assertEquals("", meta.getDate());
        assertEquals("", meta.getLanguage());
    }

    @Test
    public void testCalibreVertailuPdfRawJaXml(@TempDir Path tempDir) throws Exception {
        Path pdfPath = tempDir.resolve("sinuhe.pdf");
        try (PDDocument doc = new PDDocument()) {
            doc.addPage(new PDPage());
            doc.save(pdfPath.toFile());
        }

        PdfMetadataService pdfService = new PdfMetadataService();
        CalibreMetadataService calibreService = new CalibreMetadataService();

        DocumentMetadata calibreMeta = new DocumentMetadata();
        calibreMeta.setTitle("Sinuhe egyptiläinen");
        calibreMeta.setAuthor("Mika Waltari");
        calibreMeta.setPublisher("WSOY");
        calibreMeta.setSubject("Egypti");
        calibreMeta.setKeywords("historia, klassikko");
        calibreMeta.setDate("1945");
        calibreMeta.setLanguage("fi");

        // 1. Tyhjä PDF -> eroaa Calibresta
        var emptyRes = pdfService.lueMetatiedot(pdfPath);
        assertTrue(calibreService.eroaaPdfMetatiedoista(calibreMeta, emptyRes.getLowLevelMetadata(), emptyRes.getXmpMetadata()));

        // 2. Vain raw täsmää, XML tyhjä -> eroaa edelleen XML:stä
        pdfService.tallennaMatalanTasonMetatiedot(pdfPath, calibreMeta);
        var rawOnlyRes = pdfService.lueMetatiedot(pdfPath);
        assertFalse(calibreService.eroaaMetatiedoista(calibreMeta, rawOnlyRes.getLowLevelMetadata()));
        assertTrue(calibreService.eroaaPdfMetatiedoista(calibreMeta, rawOnlyRes.getLowLevelMetadata(), rawOnlyRes.getXmpMetadata()));

        // 3. Sekä raw että XML täsmäävät -> ei eroa
        pdfService.tallennaXmpMetatiedot(pdfPath, calibreMeta);
        var bothRes = pdfService.lueMetatiedot(pdfPath);
        assertFalse(calibreService.eroaaPdfMetatiedoista(calibreMeta, bothRes.getLowLevelMetadata(), bothRes.getXmpMetadata()));
    }

    @Test
    public void testFileItemCalibreFlagsAndI18n() {
        FileItem item = new FileItem(Path.of("kirja/testi.pdf"));
        assertFalse(item.hasCalibreMetadata());
        assertFalse(item.hasCalibreDiff());

        item.setCalibreOpfPath(Path.of("kirja/metadata.opf"));
        item.setHasCalibreDiff(true);
        assertTrue(item.hasCalibreMetadata());
        assertTrue(item.hasCalibreDiff());

        // Siirto ennen tallennusta pitää violetin tilavärin päällä, vasta onnistunut tallennus (markCalibreResolved) poistaa sen
        item.setCalibreTransferPending(true);
        assertTrue(item.isCalibreTransferPending());
        assertTrue(item.hasCalibreDiff());

        item.markCalibreResolved();
        assertTrue(item.hasCalibreMetadata());
        assertFalse(item.hasCalibreDiff());
        assertFalse(item.isCalibreTransferPending());
        assertTrue(item.isCalibreResolved());

        item.setHasCharsetError(true);
        item.markCharsetResolved();
        assertFalse(item.hasCharsetError());
        assertTrue(item.isCharsetResolved());

        assertEquals("Näytä calibre meta", I18n.get("btn.show_calibre_meta", I18n.Language.FI));
        assertEquals("Siirrä pdf:n metadataan", I18n.get("calibre.btn_transfer_pdf", I18n.Language.FI));
        assertEquals("◄ Siirrä", I18n.get("calibre.btn_transfer_field", I18n.Language.FI));
        assertEquals("Show Calibre meta", I18n.get("btn.show_calibre_meta", I18n.Language.EN));
        assertEquals("◄ Transfer", I18n.get("calibre.btn_transfer_field", I18n.Language.EN));
    }

    @Test
    public void testEtsiVastaavaPdfEpubille(@TempDir Path tempDir) throws Exception {
        Path epubPath = tempDir.resolve("Kirja.epub");
        Path pdfPath = tempDir.resolve("Kirja.pdf");
        Files.writeString(epubPath, "dummy");
        Files.writeString(pdfPath, "dummy");

        var matcher = new com.metait.modpdfmeta.service.EpubMatcherService();
        assertEquals(pdfPath, matcher.etsiVastaavaPdfTiedosto(epubPath));

        // Ilman vastaavaa PDF:ää palauttaa null
        Path soloDir = tempDir.resolve("solo");
        Files.createDirectories(soloDir);
        Path soloEpub = soloDir.resolve("Yksittainen.epub");
        Files.writeString(soloEpub, "dummy");
        assertNull(matcher.etsiVastaavaPdfTiedosto(soloEpub));
    }
}
