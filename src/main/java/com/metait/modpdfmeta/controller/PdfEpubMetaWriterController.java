package com.metait.modpdfmeta.controller;

import com.metait.modpdfmeta.model.DocumentMetadata;
import com.metait.modpdfmeta.model.FileItem;
import com.metait.modpdfmeta.service.AiMetadataExtractorService;
import com.metait.modpdfmeta.service.CalibreMetadataService;
import com.metait.modpdfmeta.service.CharsetFixerService;
import com.metait.modpdfmeta.service.EpubMatcherService;
import com.metait.modpdfmeta.service.EpubMetadataService;
import com.metait.modpdfmeta.service.PdfMetadataService;
import com.metait.modpdfmeta.service.TextMetadataExtractorService;
import com.metait.modpdfmeta.service.TextMetadataExtractorService.ExtractedField;
import com.metait.modpdfmeta.util.CalibreMetadataDialog;
import com.metait.modpdfmeta.util.DialogHelper;
import com.metait.modpdfmeta.util.FlagIconHelper;
import com.metait.modpdfmeta.util.HelpDialog;
import com.metait.modpdfmeta.util.I18n;
import com.metait.modpdfmeta.util.MetadataExtractionDialog;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.concurrent.Task;
import javafx.fxml.FXML;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.stage.Window;
import javafx.util.Duration;

import java.awt.Desktop;
import java.io.File;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.prefs.Preferences;

public class PdfEpubMetaWriterController {

    @FXML private Button btnAvaaTiedosto;
    @FXML private Button btnValitseHakemisto;
    @FXML private CheckBox cbAlihakemistot;
    @FXML private Button btnEdellinen;
    @FXML private Button btnSeuraava;
    @FXML private Button btnNimeaTiedosto;
    @FXML private Button btnEtsiEpub;
    @FXML private Button btnEtsiMetadataTekstista;
    @FXML private Button btnHaeAiMetadataa;
    @FXML private Button btnNaytaCalibreMeta;
    @FXML private ComboBox<I18n.Language> cbKieli;
    @FXML private Button btnOhje;

    // Lokalisointi-kentät (Paneelien ja kenttien otsikot)
    @FXML private Label lblLowPanelTitle;
    @FXML private Label lblLowCharsetText;
    @FXML private Label lblLowTitleLabel;
    @FXML private Label lblLowAuthorLabel;
    @FXML private Label lblLowPublisherLabel;
    @FXML private Label lblLowSubjectLabel;
    @FXML private Label lblLowKeywordsLabel;
    @FXML private Label lblLowDateLabel;
    @FXML private Label lblLowLanguageLabel;

    @FXML private Label lblXmpPanelTitle;
    @FXML private Label lblXmpStandard;
    @FXML private Label lblXmpTitleLabel;
    @FXML private Label lblXmpAuthorLabel;
    @FXML private Label lblXmpPublisherLabel;
    @FXML private Label lblXmpSubjectLabel;
    @FXML private Label lblXmpKeywordsLabel;
    @FXML private Label lblXmpDateLabel;
    @FXML private Label lblXmpLanguageLabel;

    @FXML private Label lblEpubPanelTitle;
    @FXML private Button btnSuljeEpub;
    @FXML private Label lblEpubTitleLabel;
    @FXML private Label lblEpubAuthorLabel;
    @FXML private Label lblEpubPublisherLabel;
    @FXML private Label lblEpubSubjectLabel;
    @FXML private Label lblEpubKeywordsLabel;
    @FXML private Label lblEpubDateLabel;
    @FXML private Label lblEpubLanguageLabel;

    @FXML private Button btnKopioiEpubToLow;
    @FXML private Button btnKopioiEpubToXmp;
    @FXML private Button btnKopioiLowToEpub;
    @FXML private Button btnKopioiXmpToEpub;

    @FXML private Label lblHakemisto;
    @FXML private Label lblTiedosto;
    @FXML private Label lblTiedostojaLkm;
    @FXML private ListView<FileItem> fileListView;

    @FXML private HBox boxPdfCopyBar;
    @FXML private SplitPane metaSplitPane;
    @FXML private VBox lowPanel;
    @FXML private VBox xmpPanel;
    @FXML private VBox boxEpubPdfCopy;
    @FXML private Button btnKopioiXmlToLow;
    @FXML private Button btnKopioiLowToXml;

    // Matalan tason kentät
    @FXML private ComboBox<String> cbLowCharset;
    @FXML private Label lblLowCharset;
    @FXML private HBox boxCharsetWarning;
    @FXML private Label lblCharsetWarning;
    @FXML private Button btnKorjaaMerkisto;
    @FXML private TextField tfLowTitle;
    @FXML private TextField tfLowAuthor;
    @FXML private TextField tfLowPublisher;
    @FXML private TextField tfLowSubject;
    @FXML private TextField tfLowKeywords;
    @FXML private TextField tfLowDate;
    @FXML private TextField tfLowLanguage;
    @FXML private Button btnTallennaLow;

    // Matalan tason kenttäkohtaiset siirtonuolet (Low -> XML)
    @FXML private Button btnLowTitleToXmp;
    @FXML private Button btnLowAuthorToXmp;
    @FXML private Button btnLowPublisherToXmp;
    @FXML private Button btnLowSubjectToXmp;
    @FXML private Button btnLowKeywordsToXmp;
    @FXML private Button btnLowDateToXmp;
    @FXML private Button btnLowLanguageToXmp;

    // XML / XMP -kentät
    @FXML private Label lblXmpCharset;
    @FXML private TextField tfXmpTitle;
    @FXML private TextField tfXmpAuthor;
    @FXML private TextField tfXmpPublisher;
    @FXML private TextField tfXmpSubject;
    @FXML private TextField tfXmpKeywords;
    @FXML private TextField tfXmpDate;
    @FXML private TextField tfXmpLanguage;
    @FXML private Button btnTallennaXmp;

    // XML-tason kenttäkohtaiset siirtonuolet (XML -> Low)
    @FXML private Button btnXmpTitleToLow;
    @FXML private Button btnXmpAuthorToLow;
    @FXML private Button btnXmpPublisherToLow;
    @FXML private Button btnXmpSubjectToLow;
    @FXML private Button btnXmpKeywordsToLow;
    @FXML private Button btnXmpDateToLow;
    @FXML private Button btnXmpLanguageToLow;

    // EPUB-paneeli
    @FXML private VBox epubPanel;
    @FXML private Label lblEpubTiedosto;
    @FXML private Label lblEpubCharsetText;
    @FXML private ComboBox<String> cbEpubCharset;
    @FXML private Label lblEpubCharset;
    @FXML private HBox boxEpubCharsetWarning;
    @FXML private Label lblEpubCharsetWarning;
    @FXML private Button btnKorjaaEpubMerkisto;
    @FXML private TextField tfEpubTitle;
    @FXML private TextField tfEpubAuthor;
    @FXML private TextField tfEpubPublisher;
    @FXML private TextField tfEpubSubject;
    @FXML private TextField tfEpubKeywords;
    @FXML private TextField tfEpubDate;
    @FXML private TextField tfEpubLanguage;
    @FXML private Button btnTallennaEpub;

    @FXML private Label lblStatus;

    // Palvelut
    private final PdfMetadataService pdfService = new PdfMetadataService();
    private final EpubMetadataService epubService = new EpubMetadataService();
    private final EpubMatcherService epubMatcher = new EpubMatcherService();
    private final TextMetadataExtractorService textExtractor = new TextMetadataExtractorService();
    private final AiMetadataExtractorService aiExtractor = new AiMetadataExtractorService();
    private final CalibreMetadataService calibreService = new CalibreMetadataService();

    // Tila
    private final ObservableList<FileItem> tiedostot = FXCollections.observableArrayList();
    private FileItem nykyinenTiedosto = null;
    private Path avattuEpubVertailuPolku = null;
    private Path avattuPdfVertailuPolku = null;

    private DocumentMetadata alkuperainenLow = new DocumentMetadata();
    private DocumentMetadata alkuperainenXmp = new DocumentMetadata();
    private DocumentMetadata alkuperainenEpub = new DocumentMetadata();

    private static final String PREF_LAST_DIR = "last_selected_directory";
    public static final String PREF_GUI_LANG = "app_gui_language";
    private final Preferences prefs = Preferences.userNodeForPackage(PdfEpubMetaWriterController.class);
    private File viimeisinHakemisto = null;

    private boolean latausKaynnissa = false;
    private boolean pendingCharsetFix = false;
    private boolean pendingEpubCharsetFix = false;
    private boolean pdfPaneelitNakyvissa = true;
    private boolean epubPaneeliNakyvissa = false;
    private double[] savedTwoPanelDividers = {0.5};
    private double[] savedThreePanelDividers = {0.333, 0.667};
    private boolean paivitetaanSplitPane = false;
    private boolean splitDividersReady = false;
    private Task<?> activeScanTask = null;
    private final PauseTransition singleClickDelay = new PauseTransition(Duration.millis(250));
    private long singleClickToken = 0;

    @FXML
    public void initialize() {
        try {
            String tallennettuHakemisto = prefs.get(PREF_LAST_DIR, null);
            if (tallennettuHakemisto != null) {
                File f = new File(tallennettuHakemisto);
                if (f.exists() && f.isDirectory()) {
                    viimeisinHakemisto = f;
                }
            }
        } catch (Exception ignored) {}

        fileListView.setItems(tiedostot);

        // Tiedostolistan renderöinti: rivinumero, muutosindikaattori, [PDF]/[EPUB]-tunniste ja tiedostonimi
        fileListView.setCellFactory(lv -> {
            ListCell<FileItem> cell = new ListCell<>() {
                private final Label lblIndex = new Label();
                private final Label lblDirty = new Label("*");
                private final Label lblType = new Label();
                private final Label lblName = new Label();
                private final HBox hbox = new HBox(6);

                {
                    hbox.setAlignment(Pos.CENTER_LEFT);
                    hbox.setMouseTransparent(true);
                    lblIndex.getStyleClass().add("file-list-index");
                    lblIndex.setAlignment(Pos.CENTER_RIGHT);
                    lblIndex.setMinWidth(javafx.scene.layout.Region.USE_PREF_SIZE);
                    lblDirty.getStyleClass().add("file-list-dirty");
                    lblName.getStyleClass().add("file-list-name");
                }

                @Override
                protected void updateItem(FileItem item, boolean empty) {
                    super.updateItem(item, empty);
                    if (empty || item == null) {
                        setText(null);
                        setGraphic(null);
                        getStyleClass().remove("charset-error");
                        setTooltip(null);
                    } else {
                        setText(null);
                        hbox.getChildren().clear();

                        int digits = Math.max(2, String.valueOf(Math.max(1, tiedostot.size())).length());
                        lblIndex.setPrefWidth(digits * 8 + 8);
                        lblIndex.setText((getIndex() + 1) + ".");
                        hbox.getChildren().add(lblIndex);

                        getStyleClass().remove("charset-error");
                        StringBuilder tip = new StringBuilder();
                        if (item.hasCharsetError()) {
                            getStyleClass().add("charset-error");
                            tip.append(I18n.getCurrentLanguage() == I18n.Language.FI
                                    ? "⚠️ Tiedostossa on merkistövikaa (ei-standardi merkistö tai Mojibake)"
                                    : "⚠️ Document has character encoding issues (non-standard charset or Mojibake)");
                        }
                        if (item.hasCalibreDiff()) {
                            if (tip.length() > 0) tip.append("\n");
                            tip.append("🟣 ").append(I18n.get("calibre.tooltip_diff"));
                        }
                        if (tip.length() > 0) {
                            setTooltip(new Tooltip(tip.toString()));
                        } else {
                            setTooltip(null);
                        }

                        if (item.isDirty()) {
                            hbox.getChildren().add(lblDirty);
                        }

                        lblType.getStyleClass().removeAll("badge-pdf", "badge-epub", "badge-muu", "badge-calibre-diff");
                        if (item.isPdf()) {
                            lblType.setText("[PDF]");
                            lblType.getStyleClass().add("badge-pdf");
                            if (item.hasCalibreDiff()) {
                                lblType.getStyleClass().add("badge-calibre-diff");
                            }
                        } else if (item.isEpub()) {
                            lblType.setText("[EPUB]");
                            lblType.getStyleClass().add("badge-epub");
                            if (item.hasCalibreDiff()) {
                                lblType.getStyleClass().add("badge-calibre-diff");
                            }
                        } else {
                            lblType.setText("[MUU]");
                            lblType.getStyleClass().add("badge-muu");
                        }
                        hbox.getChildren().add(lblType);

                        lblName.setText(item.getFileName());
                        hbox.getChildren().add(lblName);

                        setGraphic(hbox);
                    }
                }
            };
            // Erotetaan 1x-klikkaus (rivin valinta) ja 2x-klikkaus (avaus ulkoisella katseluohjelmalla),
            // jotta kaksoisklikkaus ei koskaan aktivoi 1x-valintaa tai tallentamattomien muutosten kyselyä.
            cell.addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
                if (!cell.isEmpty() && event.getButton() == MouseButton.PRIMARY) {
                    event.consume();
                    fileListView.requestFocus();
                    FileItem clickedItem = cell.getItem();
                    if (clickedItem == null) return;

                    if (event.getClickCount() == 1) {
                        long token = ++singleClickToken;
                        singleClickDelay.stop();
                        singleClickDelay.setOnFinished(ev -> Platform.runLater(() -> {
                            // Suoritetaan valinta Platform.runLater-kutsulla PauseTransitionin animaatiopulssin ulkopuolella,
                            // jotta Dialog.showAndWait() (tallennuskysely / lukuvirhe) ei heitä IllegalStateExceptionia.
                            if (token == singleClickToken && tiedostot.contains(clickedItem)) {
                                fileListView.getSelectionModel().select(clickedItem);
                            }
                        }));
                        singleClickDelay.playFromStart();
                    } else if (event.getClickCount() >= 2) {
                        singleClickToken++;
                        singleClickDelay.stop();
                        if (event.getClickCount() == 2) {
                            avaaTiedostoJarjestelmassa(clickedItem.getPath());
                        }
                    }
                }
            });
            cell.addEventFilter(MouseEvent.MOUSE_CLICKED, event -> {
                if (!cell.isEmpty() && event.getButton() == MouseButton.PRIMARY) {
                    event.consume();
                }
            });
            return cell;
        });

        fileListView.getSelectionModel().selectedItemProperty().addListener((obs, vanha, uusi) -> {
            if (latausKaynnissa) return;
            if (uusi != null && uusi != nykyinenTiedosto) {
                if (!tarkistaTallentamattomatEnnenSiirtymista()) {
                    // Palautetaan vanha valinta
                    FileItem palautettava = nykyinenTiedosto != null ? nykyinenTiedosto : vanha;
                    Platform.runLater(() -> fileListView.getSelectionModel().select(palautettava));
                    return;
                }
                avaaTiedostoKasittelyyn(uusi);
            }
        });

        // Kuunnellaan tekstikenttien muutoksia tallennuspainikkeiden aktivointia varten
        lisaaMuutosKuuntelijat();

        cbLowCharset.getItems().setAll(
                "Automaattinen",
                "UTF-8",
                "Windows-1252",
                "ISO-8859-1",
                "UTF-16BE"
        );
        cbLowCharset.getSelectionModel().select("Automaattinen");
        cbLowCharset.setDisable(true);

        if (cbEpubCharset != null) {
            cbEpubCharset.getItems().setAll(
                    "Automaattinen",
                    "UTF-8",
                    "Windows-1252",
                    "ISO-8859-1",
                    "UTF-16BE"
            );
            cbEpubCharset.getSelectionModel().select("Automaattinen");
            cbEpubCharset.setDisable(true);
        }

        // Alustetaan metatietopaneelien SplitPane näyttämään alkuun PDF-paneelit (Raw + XML)
        paivitaMetaSplitPane();

        // Kielivalitsin (aidot lippukuvakkeet ja 2-kirjaimiset koodit: FI, EN, SV, DE, FR, ES)
        cbKieli.getItems().setAll(I18n.Language.values());
        cbKieli.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(I18n.Language item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    setText(" " + item.getCode().toUpperCase() + "  " + item.getNativeName());
                    setGraphic(FlagIconHelper.createFlagView(item.getCode(), 20, 14));
                }
            }
        });
        cbKieli.setButtonCell(new ListCell<>() {
            @Override
            protected void updateItem(I18n.Language item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    setText(" " + item.getCode().toUpperCase());
                    setGraphic(FlagIconHelper.createFlagView(item.getCode(), 20, 14));
                }
            }
        });

        String tallennettuKieli = prefs.get(PREF_GUI_LANG, "FI");
        I18n.Language alkukieli = I18n.Language.fromCode(tallennettuKieli);
        I18n.setCurrentLanguage(alkukieli);
        cbKieli.setValue(alkukieli);
        paivitaKieliasetukset();

        paivitaKenttaSiirtoPainikkeet(false);
    }

    private void lisaaMuutosKuuntelijat() {
        TextField[] lowFields = {tfLowTitle, tfLowAuthor, tfLowPublisher, tfLowSubject, tfLowKeywords, tfLowDate, tfLowLanguage};
        for (TextField tf : lowFields) {
            tf.textProperty().addListener((obs, o, n) -> paivitaMuutosTilat());
        }

        TextField[] xmpFields = {tfXmpTitle, tfXmpAuthor, tfXmpPublisher, tfXmpSubject, tfXmpKeywords, tfXmpDate, tfXmpLanguage};
        for (TextField tf : xmpFields) {
            tf.textProperty().addListener((obs, o, n) -> paivitaMuutosTilat());
        }

        TextField[] epubFields = {tfEpubTitle, tfEpubAuthor, tfEpubPublisher, tfEpubSubject, tfEpubKeywords, tfEpubDate, tfEpubLanguage};
        for (TextField tf : epubFields) {
            tf.textProperty().addListener((obs, o, n) -> paivitaMuutosTilat());
        }
    }

    private Path haeKohdePdfPolku() {
        if (nykyinenTiedosto != null && nykyinenTiedosto.isPdf()) {
            return nykyinenTiedosto.getPath();
        }
        return avattuPdfVertailuPolku;
    }

    private Path haeKohdeEpubPolku() {
        if (nykyinenTiedosto != null && nykyinenTiedosto.isEpub()) {
            return nykyinenTiedosto.getPath();
        }
        return avattuEpubVertailuPolku;
    }

    private void asetaPdfPaneelitNakyviksi(boolean visible) {
        pdfPaneelitNakyvissa = visible;
        if (boxPdfCopyBar != null) {
            boxPdfCopyBar.setVisible(visible);
            boxPdfCopyBar.setManaged(visible);
        }
        if (lowPanel != null) {
            lowPanel.setVisible(visible);
            lowPanel.setManaged(visible);
        }
        if (xmpPanel != null) {
            xmpPanel.setVisible(visible);
            xmpPanel.setManaged(visible);
        }
        if (boxEpubPdfCopy != null) {
            boxEpubPdfCopy.setVisible(visible);
            boxEpubPdfCopy.setManaged(visible);
        }
        paivitaMetaSplitPane();
    }

    private void asetaEpubPaneeliNakyvaksi(boolean visible) {
        epubPaneeliNakyvissa = visible;
        if (epubPanel != null) {
            epubPanel.setVisible(visible);
            epubPanel.setManaged(visible);
        }
        paivitaMetaSplitPane();
    }

    /**
     * Synkronoi metatietojen SplitPanen sisältämät paneelit (Raw, XML, EPUB) niin,
     * että vain näkyvissä olevat paneelit ovat SplitPanessa ja käyttäjän vetämät jakorajojen paikat säilyvät.
     */
    private void paivitaMetaSplitPane() {
        if (metaSplitPane == null) return;

        // Tallennetaan käyttäjän säätämät jakorajojen paikat ennen paneelien vaihtoa
        if (!paivitetaanSplitPane && splitDividersReady && metaSplitPane.getWidth() > 100) {
            double[] currentPos = metaSplitPane.getDividerPositions();
            if (currentPos.length == 1 && currentPos[0] > 0.05 && currentPos[0] < 0.95) {
                savedTwoPanelDividers = currentPos;
            } else if (currentPos.length == 2
                    && currentPos[0] > 0.05 && currentPos[1] < 0.95 && currentPos[1] - currentPos[0] > 0.05) {
                savedThreePanelDividers = currentPos;
            }
        }

        List<Node> desired = new ArrayList<>();
        if (pdfPaneelitNakyvissa) {
            if (lowPanel != null) desired.add(lowPanel);
            if (xmpPanel != null) desired.add(xmpPanel);
        }
        if (epubPaneeliNakyvissa && epubPanel != null) {
            desired.add(epubPanel);
        }

        if (metaSplitPane.getItems().equals(desired)) {
            return;
        }

        paivitetaanSplitPane = true;
        splitDividersReady = false;
        try {
            metaSplitPane.getItems().setAll(desired);
            for (Node n : desired) {
                n.setVisible(true);
                n.setManaged(true);
            }
            if (desired.size() == 2) {
                final double[] target = savedTwoPanelDividers.clone();
                Platform.runLater(() -> {
                    if (metaSplitPane.getItems().size() == 2) {
                        metaSplitPane.setDividerPositions(target);
                        splitDividersReady = true;
                    }
                });
            } else if (desired.size() == 3) {
                final double[] target = savedThreePanelDividers.clone();
                Platform.runLater(() -> {
                    if (metaSplitPane.getItems().size() == 3) {
                        metaSplitPane.setDividerPositions(target);
                        splitDividersReady = true;
                    }
                });
            } else {
                splitDividersReady = true;
            }
        } finally {
            paivitetaanSplitPane = false;
        }
    }

    private void asetaPdfKentatAktiiviseksi(boolean enabled) {
        TextField[] pdfFields = {
                tfLowTitle, tfLowAuthor, tfLowPublisher, tfLowSubject, tfLowKeywords, tfLowDate, tfLowLanguage,
                tfXmpTitle, tfXmpAuthor, tfXmpPublisher, tfXmpSubject, tfXmpKeywords, tfXmpDate, tfXmpLanguage
        };
        for (TextField tf : pdfFields) {
            if (tf != null) tf.setDisable(!enabled);
        }
        if (btnKopioiEpubToLow != null) btnKopioiEpubToLow.setDisable(!enabled);
        if (btnKopioiEpubToXmp != null) btnKopioiEpubToXmp.setDisable(!enabled);
        if (btnKopioiLowToEpub != null) btnKopioiLowToEpub.setDisable(!enabled);
        if (btnKopioiXmpToEpub != null) btnKopioiXmpToEpub.setDisable(!enabled);
    }

    private void paivitaMuutosTilat() {
        if (latausKaynnissa || nykyinenTiedosto == null) {
            btnTallennaLow.setDisable(true);
            btnTallennaXmp.setDisable(true);
            btnTallennaEpub.setDisable(true);
            return;
        }

        boolean hasPdfTarget = haeKohdePdfPolku() != null;
        boolean hasEpubTarget = haeKohdeEpubPolku() != null;

        boolean lowChanged = hasPdfTarget && (pendingCharsetFix || !kerääLowKentat().equals(alkuperainenLow));
        boolean xmpChanged = hasPdfTarget && !kerääXmpKentat().equals(alkuperainenXmp);
        boolean epubChanged = hasEpubTarget && epubPanel.isVisible() && (pendingEpubCharsetFix || !kerääEpubKentat().equals(alkuperainenEpub));

        btnTallennaLow.setDisable(!lowChanged);
        btnTallennaXmp.setDisable(!xmpChanged);
        btnTallennaEpub.setDisable(!epubChanged);

        boolean dirty = lowChanged || xmpChanged || epubChanged;
        if (nykyinenTiedosto.isDirty() != dirty) {
            nykyinenTiedosto.setDirty(dirty);
            fileListView.refresh();
        }
    }

    private boolean tarkistaTallentamattomatEnnenSiirtymista() {
        if (nykyinenTiedosto == null || !nykyinenTiedosto.isDirty()) {
            return true;
        }

        var valinta = DialogHelper.kysyTallennetaanko(nykyinenTiedosto.getFileName());
        if (valinta == DialogHelper.UnsavedPromptResult.CANCEL) {
            return false;
        } else if (valinta == DialogHelper.UnsavedPromptResult.SAVE) {
            return tallennaKaikkiMuuttuneet();
        } else {
            // Hylätään muutokset
            pendingCharsetFix = false;
            pendingEpubCharsetFix = false;
            nykyinenTiedosto.setDirty(false);
            nykyinenTiedosto.setCalibreTransferPending(false);
            fileListView.refresh();
            return true;
        }
    }

    private boolean tallennaKaikkiMuuttuneet() {
        boolean allOk = true;
        if (!btnTallennaLow.isDisable()) {
            allOk &= tallennaLowSisainen();
        }
        if (!btnTallennaXmp.isDisable()) {
            allOk &= tallennaXmpSisainen();
        }
        if (!btnTallennaEpub.isDisable()) {
            allOk &= tallennaEpubSisainen();
        }
        if (allOk && nykyinenTiedosto != null) {
            nykyinenTiedosto.setDirty(false);
            fileListView.refresh();
        }
        return allOk;
    }

    private File haeAlkuHakemisto() {
        if (viimeisinHakemisto != null && viimeisinHakemisto.exists() && viimeisinHakemisto.isDirectory()) {
            return viimeisinHakemisto;
        }
        File home = new File(System.getProperty("user.home"));
        return (home.exists() && home.isDirectory()) ? home : null;
    }

    private void asetaViimeisinHakemisto(File dir) {
        if (dir != null && dir.exists() && dir.isDirectory()) {
            this.viimeisinHakemisto = dir;
            try {
                prefs.put(PREF_LAST_DIR, dir.getAbsolutePath());
            } catch (Exception ignored) {}
        }
    }

    private void peruutaTaustaSkannaus() {
        singleClickToken++;
        singleClickDelay.stop();
        if (activeScanTask != null) {
            activeScanTask.cancel();
            activeScanTask = null;
        }
    }

    @FXML
    private void onAvaaTiedosto() {
        if (!tarkistaTallentamattomatEnnenSiirtymista()) return;

        FileChooser fc = new FileChooser();
        fc.setTitle("Avaa PDF- tai EPUB-tiedosto");

        File alkuHakemisto = haeAlkuHakemisto();
        if (alkuHakemisto != null) {
            fc.setInitialDirectory(alkuHakemisto);
        }

        fc.getExtensionFilters().addAll(
                new FileChooser.ExtensionFilter("PDF ja EPUB tiedostot (*.pdf, *.epub)", "*.pdf", "*.epub", "*.PDF", "*.EPUB"),
                new FileChooser.ExtensionFilter("PDF-tiedostot (*.pdf)", "*.pdf", "*.PDF"),
                new FileChooser.ExtensionFilter("EPUB-tiedostot (*.epub)", "*.epub", "*.EPUB")
        );

        Stage stage = (Stage) btnAvaaTiedosto.getScene().getWindow();
        List<File> valitut = fc.showOpenMultipleDialog(stage);
        if (valitut != null && !valitut.isEmpty()) {
            peruutaTaustaSkannaus();
            asetaViimeisinHakemisto(valitut.get(0).getParentFile());
            tiedostot.clear();
            List<FileItem> avatut = new ArrayList<>();
            for (File file : valitut) {
                avatut.add(new FileItem(file.toPath()));
            }
            tiedostot.addAll(avatut);
            paivitaTiedostojaLkmLabel();
            paivitaHakemistoLabel(valitut.get(0).getParent());
            fileListView.getSelectionModel().select(0);
            paivitaNavigointiPainikkeet();

            // Tarkistetaan merkistövirheet taustasäikeessä, jotta dialogi sulkeutuu välittömästi
            Platform.runLater(() -> kaynnistaTiedostojenTaustatarkistus(avatut));
        }
    }

    @FXML
    private void onValitseHakemisto() {
        if (!tarkistaTallentamattomatEnnenSiirtymista()) return;

        DirectoryChooser dc = new DirectoryChooser();
        dc.setTitle("Valitse tarkasteltava hakemisto");

        File alkuHakemisto = haeAlkuHakemisto();
        if (alkuHakemisto != null) {
            dc.setInitialDirectory(alkuHakemisto);
        }

        Stage stage = (Stage) btnValitseHakemisto.getScene().getWindow();
        File dir = dc.showDialog(stage);
        if (dir != null) {
            peruutaTaustaSkannaus();
            asetaViimeisinHakemisto(dir);
            Path dirPath = dir.toPath();
            paivitaHakemistoLabel(dirPath.toString());
            tiedostot.clear();
            nykyinenTiedosto = null;
            tyhjennaKentat();
            paivitaTiedostojaLkmLabel();
            paivitaNavigointiPainikkeet();

            boolean recursive = cbAlihakemistot.isSelected();
            lblStatus.setText("Skannataan hakemistoa: " + dirPath.getFileName() + "...");

            // Ajetaan taustasäikeessä (Platform.runLater antaa natiivin GTK-hakemistodialogin sulkeutua heti!)
            Platform.runLater(() -> kaynnistaHakemistonSkannaus(dirPath, recursive));
        }
    }

    private void kaynnistaHakemistonSkannaus(Path dirPath, boolean recursive) {
        peruutaTaustaSkannaus();

        Task<Void> scanTask = new Task<>() {
            @Override
            protected Void call() {
                // Vaihe 1: Nopea hakemistopuun ja Calibre metadata.opf -polkujen skannaus (ei PDF/EPUB-parsintaa)
                List<FileItem> loydetyt = new ArrayList<>();
                skannaaHakemistoPolut(dirPath, loydetyt, recursive, this);
                if (isCancelled()) return null;

                loydetyt.sort((a, b) -> a.getFileName().compareToIgnoreCase(b.getFileName()));

                Platform.runLater(() -> {
                    if (isCancelled()) return;
                    tiedostot.setAll(loydetyt);
                    paivitaTiedostojaLkmLabel();
                    if (!tiedostot.isEmpty()) {
                        fileListView.getSelectionModel().select(0);
                        lblStatus.setText("Löydetty " + loydetyt.size() + " tiedostoa. Tarkistetaan merkistö- ja Calibre-metatietoja taustalla...");
                    } else {
                        tyhjennaKentat();
                        lblStatus.setText("Hakemistosta ei löytynyt PDF- tai EPUB-tiedostoja.");
                    }
                    paivitaNavigointiPainikkeet();
                });

                if (loydetyt.isEmpty() || isCancelled()) {
                    return null;
                }

                // Vaihe 2: Metatietojen tarkistus taustasäikeessä (merkistövirheet ja Calibre-erot)
                tarkistaTiedostotTaustalla(loydetyt, this);
                return null;
            }
        };

        activeScanTask = scanTask;
        Thread worker = new Thread(scanTask, "modpdfmeta-dir-scanner");
        worker.setDaemon(true);
        worker.start();
    }

    private void kaynnistaTiedostojenTaustatarkistus(List<FileItem> items) {
        peruutaTaustaSkannaus();
        if (items == null || items.isEmpty()) return;

        Task<Void> checkTask = new Task<>() {
            @Override
            protected Void call() {
                tarkistaTiedostotTaustalla(items, this);
                return null;
            }
        };

        activeScanTask = checkTask;
        Thread worker = new Thread(checkTask, "modpdfmeta-file-checker");
        worker.setDaemon(true);
        worker.start();
    }

    private void skannaaHakemistoPolut(Path dir, List<FileItem> result, boolean recursive, Task<?> task) {
        if (task != null && task.isCancelled()) return;

        List<Path> subDirs = new ArrayList<>();
        List<Path> bookFiles = new ArrayList<>();
        Path opfPath = null;
        boolean hasMobi = false;

        try (DirectoryStream<Path> stream = Files.newDirectoryStream(dir)) {
            for (Path entry : stream) {
                if (task != null && task.isCancelled()) return;
                if (Files.isDirectory(entry) && recursive) {
                    subDirs.add(entry);
                } else if (Files.isRegularFile(entry)) {
                    String name = entry.getFileName().toString().toLowerCase();
                    if (name.equals("metadata.opf")) {
                        opfPath = entry;
                    } else if (name.endsWith(".pdf") || name.endsWith(".epub")) {
                        bookFiles.add(entry);
                    } else if (name.endsWith(".mobi")) {
                        hasMobi = true;
                    }
                }
            }
        } catch (IOException ignored) {}

        // Calibre-kirjahakemiston tunnistus: "Lue myös alihakemistot" on päällä ja kansiossa on metadata.opf sekä .pdf/.epub/.mobi
        boolean isCalibreDir = recursive && opfPath != null && (!bookFiles.isEmpty() || hasMobi);

        for (Path entry : bookFiles) {
            FileItem fi = new FileItem(entry);
            if (isCalibreDir) {
                fi.setCalibreOpfPath(opfPath);
            }
            result.add(fi);
        }

        for (Path sub : subDirs) {
            if (task != null && task.isCancelled()) return;
            skannaaHakemistoPolut(sub, result, true, task);
        }
    }

    private void tarkistaTiedostotTaustalla(List<FileItem> items, Task<?> task) {
        Map<Path, DocumentMetadata> opfCache = new HashMap<>();
        Map<Path, Boolean> pdfCharsetErrorCache = new HashMap<>();
        int total = items.size();
        int processed = 0;
        int calibreDiffCount = 0;
        int charsetErrorCount = 0;
        long lastUiRefresh = System.currentTimeMillis();

        for (FileItem fi : items) {
            if (task.isCancelled()) return;

            DocumentMetadata calibreMeta = null;
            if (fi.hasCalibreMetadata() && !fi.isCalibreResolved()) {
                Path opfPath = fi.getCalibreOpfPath();
                if (opfCache.containsKey(opfPath)) {
                    calibreMeta = opfCache.get(opfPath);
                } else {
                    try {
                        calibreMeta = calibreService.lueMetatiedot(opfPath);
                    } catch (Throwable ignored) {
                        calibreMeta = null;
                    }
                    opfCache.put(opfPath, calibreMeta);
                }
            }

            try {
                if (fi.isPdf()) {
                    if (calibreMeta != null) {
                        var pdfRes = pdfService.lueMetatiedot(fi.getPath());
                        boolean pdfErr = onkoPdfTuloksessaMerkistovikaa(pdfRes);
                        pdfCharsetErrorCache.put(fi.getPath(), pdfErr);
                        if (!fi.isCharsetResolved()) {
                            fi.setHasCharsetError(pdfErr);
                        }
                        if (!fi.isCalibreResolved() &&
                                calibreService.eroaaPdfMetatiedoista(calibreMeta, pdfRes.getLowLevelMetadata(), pdfRes.getXmpMetadata())) {
                            fi.setHasCalibreDiff(true);
                        }
                    } else if (!fi.isCharsetResolved()) {
                        boolean pdfErr = pdfCharsetErrorCache.computeIfAbsent(fi.getPath(), this::tarkistaPdfMerkistovika);
                        fi.setHasCharsetError(pdfErr);
                    }
                } else if (fi.isEpub()) {
                    if (!fi.isCharsetResolved()) {
                        boolean epubErr = epubService.onkoMerkistovikaa(fi.getPath());
                        boolean pairedPdfErr = false;
                        Path matchingPdf = epubMatcher.etsiVastaavaPdfTiedosto(fi.getPath());
                        if (matchingPdf != null) {
                            pairedPdfErr = pdfCharsetErrorCache.computeIfAbsent(matchingPdf, this::tarkistaPdfMerkistovika);
                        }
                        fi.setHasCharsetError(epubErr || pairedPdfErr);
                    }
                    if (calibreMeta != null && !fi.isCalibreResolved()) {
                        DocumentMetadata epubMeta = epubService.lueMetatiedot(fi.getPath());
                        if (calibreService.eroaaMetatiedoista(calibreMeta, epubMeta)) {
                            fi.setHasCalibreDiff(true);
                        }
                    }
                }
            } catch (Throwable ignored) {
                // Korruptoitunut tai lukukelvoton tiedosto ohitetaan kaatamatta skannausta
            }

            if (fi.hasCalibreDiff()) calibreDiffCount++;
            if (fi.hasCharsetError()) charsetErrorCount++;
            processed++;

            long now = System.currentTimeMillis();
            if (now - lastUiRefresh >= 200 || processed == total) {
                lastUiRefresh = now;
                final int p = processed;
                final int cCount = calibreDiffCount;
                final int eCount = charsetErrorCount;
                Platform.runLater(() -> {
                    if (task.isCancelled()) return;
                    fileListView.refresh();
                    if (p < total) {
                        lblStatus.setText("Tarkistetaan metatietoja: " + p + " / " + total + "...");
                    } else {
                        lblStatus.setText("Skannaus valmis: " + total + " tiedostoa (Calibre-eroja: " + cCount + ", merkistövirheitä: " + eCount + ").");
                    }
                });
            }
        }
    }

    private boolean onkoPdfTuloksessaMerkistovikaa(PdfMetadataService.PdfReadResult pdfRes) {
        if (pdfRes == null) return false;
        return pdfRes.hasCharsetError() || CharsetFixerService.onkoMerkistoVikaa(
                pdfRes.getLowLevelMetadata().getDetectedCharset(),
                pdfRes.getLowLevelMetadata().getTitle(),
                pdfRes.getLowLevelMetadata().getAuthor(),
                pdfRes.getLowLevelMetadata().getSubject(),
                pdfRes.getLowLevelMetadata().getKeywords());
    }

    private boolean tarkistaPdfMerkistovika(Path pdfPath) {
        if (pdfPath == null) return false;
        try {
            return onkoPdfTuloksessaMerkistovikaa(pdfService.lueMetatiedot(pdfPath));
        } catch (Throwable ignored) {
            return pdfService.onkoMerkistovikaa(pdfPath);
        }
    }

    private void avaaTiedostoKasittelyyn(FileItem item) {
        nykyinenTiedosto = item;
        paivitaTiedostoLabel(item.getFileName());
        lblStatus.setText("Luetaan metatietoja tiedostosta: " + item.getFileName());

        latausKaynnissa = true;
        pendingCharsetFix = false;
        pendingEpubCharsetFix = false;
        try {
            suljeEpubPanelSisainen();
            avattuPdfVertailuPolku = null;
            if (item.isPdf()) {
                asetaPdfPaneelitNakyviksi(true);
                asetaPdfKentatAktiiviseksi(true);
                var res = pdfService.lueMetatiedot(item.getPath());

                taytaLowKentat(res.getLowLevelMetadata());
                taytaXmpKentat(res.getXmpMetadata());
                alkuperainenLow = kerääLowKentat();
                alkuperainenLow.setDetectedCharset(res.getLowLevelMetadata().getDetectedCharset());
                alkuperainenXmp = kerääXmpKentat();
                alkuperainenXmp.setDetectedCharset(res.getXmpMetadata().getDetectedCharset());

                cbLowCharset.setDisable(false);
                cbLowCharset.getSelectionModel().select("Automaattinen");
                paivitaMerkistoVaroitus(res.getLowLevelMetadata().getDetectedCharset());

                boolean hasError = res.hasCharsetError() || CharsetFixerService.onkoMerkistoVikaa(
                        res.getLowLevelMetadata().getDetectedCharset(),
                        res.getLowLevelMetadata().getTitle(),
                        res.getLowLevelMetadata().getAuthor(),
                        res.getLowLevelMetadata().getSubject(),
                        res.getLowLevelMetadata().getKeywords());
                if (!item.isCharsetResolved() && item.hasCharsetError() != hasError) {
                    item.setHasCharsetError(hasError);
                    fileListView.refresh();
                }

                if (item.hasCalibreMetadata() && !item.isCalibreResolved()) {
                    try {
                        DocumentMetadata calMeta = calibreService.lueMetatiedot(item.getCalibreOpfPath());
                        boolean calDiff = calibreService.eroaaPdfMetatiedoista(calMeta, res.getLowLevelMetadata(), res.getXmpMetadata());
                        if (item.hasCalibreDiff() != calDiff) {
                            item.setHasCalibreDiff(calDiff);
                            fileListView.refresh();
                        }
                    } catch (Throwable ignored) {}
                }

                btnKopioiXmlToLow.setDisable(false);
                btnKopioiLowToXml.setDisable(false);
                paivitaKenttaSiirtoPainikkeet(true);
                btnEtsiEpub.setDisable(false);
                btnNimeaTiedosto.setDisable(false);
                btnEtsiMetadataTekstista.setDisable(false);
                btnHaeAiMetadataa.setDisable(false);
                if (btnNaytaCalibreMeta != null) btnNaytaCalibreMeta.setDisable(!item.hasCalibreMetadata());
                lblStatus.setText("PDF-metatiedot luettu onnistuneesti.");
            } else if (item.isEpub()) {
                var res = epubService.lueMetatiedot(item.getPath());
                taytaEpubKentat(res);
                alkuperainenEpub = kerääEpubKentat();
                alkuperainenEpub.setDetectedCharset(res.getDetectedCharset());

                if (cbEpubCharset != null) {
                    cbEpubCharset.setDisable(false);
                    cbEpubCharset.getSelectionModel().select("Automaattinen");
                }
                paivitaEpubMerkistoVaroitus(res.getDetectedCharset());

                boolean hasEpubCharsetError = epubService.onkoMerkistovikaa(item.getPath())
                        || CharsetFixerService.onkoMerkistoVikaa(res.getDetectedCharset(),
                                res.getTitle(), res.getAuthor(), res.getPublisher(), res.getSubject(), res.getKeywords());

                lblEpubTiedosto.setText("Tiedosto: " + item.getFileName());
                asetaEpubPaneeliNakyvaksi(true);
                if (btnSuljeEpub != null) {
                    btnSuljeEpub.setVisible(false);
                    btnSuljeEpub.setManaged(false);
                }

                if (item.hasCalibreMetadata() && !item.isCalibreResolved()) {
                    try {
                        DocumentMetadata calMeta = calibreService.lueMetatiedot(item.getCalibreOpfPath());
                        boolean calDiff = calibreService.eroaaMetatiedoista(calMeta, res);
                        if (item.hasCalibreDiff() != calDiff) {
                            item.setHasCalibreDiff(calDiff);
                            fileListView.refresh();
                        }
                    } catch (Throwable ignored) {}
                }

                // Jos samassa hakemistossa on vastaava PDF (esim. Calibre-kirjakansio), näytetään ja ladataan PDF-kentät vertailuun ja kopiointiin
                boolean pairedPdfHasCharsetError = false;
                Path matchingPdf = epubMatcher.etsiVastaavaPdfTiedosto(item.getPath());
                if (matchingPdf != null) {
                    try {
                        var pdfRes = pdfService.lueMetatiedot(matchingPdf);
                        avattuPdfVertailuPolku = matchingPdf;
                        asetaPdfPaneelitNakyviksi(true);
                        asetaPdfKentatAktiiviseksi(true);
                        taytaLowKentat(pdfRes.getLowLevelMetadata());
                        taytaXmpKentat(pdfRes.getXmpMetadata());
                        alkuperainenLow = kerääLowKentat();
                        alkuperainenLow.setDetectedCharset(pdfRes.getLowLevelMetadata().getDetectedCharset());
                        alkuperainenXmp = kerääXmpKentat();
                        alkuperainenXmp.setDetectedCharset(pdfRes.getXmpMetadata().getDetectedCharset());

                        cbLowCharset.setDisable(false);
                        cbLowCharset.getSelectionModel().select("Automaattinen");
                        paivitaMerkistoVaroitus(pdfRes.getLowLevelMetadata().getDetectedCharset());
                        pairedPdfHasCharsetError = pdfRes.hasCharsetError() || CharsetFixerService.onkoMerkistoVikaa(
                                pdfRes.getLowLevelMetadata().getDetectedCharset(),
                                pdfRes.getLowLevelMetadata().getTitle(),
                                pdfRes.getLowLevelMetadata().getAuthor(),
                                pdfRes.getLowLevelMetadata().getSubject(),
                                pdfRes.getLowLevelMetadata().getKeywords());
                        btnKopioiXmlToLow.setDisable(false);
                        btnKopioiLowToXml.setDisable(false);
                        paivitaKenttaSiirtoPainikkeet(true);
                        paivitaTiedostoLabel(item.getFileName() + "  (PDF: " + matchingPdf.getFileName() + ")");
                        lblStatus.setText("EPUB-metatiedot ja vastaava PDF (" + matchingPdf.getFileName() + ") luettu.");
                    } catch (Throwable ignored) {
                        avattuPdfVertailuPolku = null;
                    }
                }

                boolean rowHasCharsetError = hasEpubCharsetError || pairedPdfHasCharsetError;
                if (!item.isCharsetResolved() && item.hasCharsetError() != rowHasCharsetError) {
                    item.setHasCharsetError(rowHasCharsetError);
                    fileListView.refresh();
                }

                if (avattuPdfVertailuPolku == null) {
                    // Ei vastaavaa PDF-tiedostoa -> piilotetaan PDF-paneelit ja näytetään vain EPUB-editointikentät
                    tyhjennaLowKentat();
                    tyhjennaXmpKentat();
                    alkuperainenLow = new DocumentMetadata();
                    alkuperainenXmp = new DocumentMetadata();
                    asetaPdfKentatAktiiviseksi(false);
                    asetaPdfPaneelitNakyviksi(false);
                    cbLowCharset.setDisable(true);
                    if (boxCharsetWarning != null) {
                        boxCharsetWarning.setVisible(false);
                        boxCharsetWarning.setManaged(false);
                    }
                    btnKopioiXmlToLow.setDisable(true);
                    btnKopioiLowToXml.setDisable(true);
                    paivitaKenttaSiirtoPainikkeet(false);
                    lblStatus.setText("EPUB-metatiedot luettu.");
                }

                btnEtsiEpub.setDisable(true);
                btnNimeaTiedosto.setDisable(false);
                btnEtsiMetadataTekstista.setDisable(false);
                btnHaeAiMetadataa.setDisable(false);
                if (btnNaytaCalibreMeta != null) btnNaytaCalibreMeta.setDisable(!item.hasCalibreMetadata());
            }
        } catch (Exception e) {
            e.printStackTrace();
            tyhjennaKentat();
            paivitaTiedostoLabel(item.getFileName());
            cbLowCharset.setDisable(true);
            if (boxCharsetWarning != null) {
                boxCharsetWarning.setVisible(false);
                boxCharsetWarning.setManaged(false);
            }
            paivitaKenttaSiirtoPainikkeet(false);
            btnEtsiMetadataTekstista.setDisable(true);
            btnHaeAiMetadataa.setDisable(true);
            if (btnNaytaCalibreMeta != null) btnNaytaCalibreMeta.setDisable(true);
            DialogHelper.naytaVirhe("Virhe tiedoston luvussa", "Metatietojen luku epäonnistui: " + e.getMessage());
            lblStatus.setText("Virhe luettaessa metatietoja: " + e.getMessage());
        } finally {
            latausKaynnissa = false;
            paivitaMuutosTilat();
            paivitaNavigointiPainikkeet();
        }
    }

    private void paivitaNavigointiPainikkeet() {
        int idx = fileListView.getSelectionModel().getSelectedIndex();
        int size = tiedostot.size();
        btnEdellinen.setDisable(size <= 1 || idx <= 0);
        btnSeuraava.setDisable(size <= 1 || idx < 0 || idx >= size - 1);
    }

    @FXML
    private void onEdellinen() {
        if (!tarkistaTallentamattomatEnnenSiirtymista()) return;
        int idx = fileListView.getSelectionModel().getSelectedIndex();
        if (idx > 0) {
            fileListView.getSelectionModel().select(idx - 1);
        }
    }

    @FXML
    private void onSeuraava() {
        if (!tarkistaTallentamattomatEnnenSiirtymista()) return;
        int idx = fileListView.getSelectionModel().getSelectedIndex();
        if (idx >= 0 && idx < tiedostot.size() - 1) {
            fileListView.getSelectionModel().select(idx + 1);
        }
    }

    @FXML
    private void onNimeaTiedosto() {
        if (nykyinenTiedosto == null) return;
        String nykyinenNimi = nykyinenTiedosto.getFileName();
        Optional<String> uusiNimiOpt = DialogHelper.kysyUusiTiedostonimi(nykyinenNimi);
        if (uusiNimiOpt.isPresent() && !uusiNimiOpt.get().trim().isEmpty()) {
            String uusiNimi = uusiNimiOpt.get().trim();
            if (uusiNimi.equals(nykyinenNimi)) return;

            Path nykyinenPolku = nykyinenTiedosto.getPath();
            Path uusiPolku = nykyinenPolku.resolveSibling(uusiNimi);

            try {
                Files.move(nykyinenPolku, uusiPolku);
                nykyinenTiedosto.setPath(uusiPolku);
                paivitaTiedostoLabel(uusiNimi);
                fileListView.refresh();
                lblStatus.setText("Tiedosto nimettiin uudelleen: " + uusiNimi);
            } catch (Exception e) {
                DialogHelper.naytaVirhe("Nimeämisvirhe", "Tiedoston nimeäminen epäonnistui: " + e.getMessage());
            }
        }
    }

    /**
     * Avaa tiedoston käyttöjärjestelmän oletusohjelmalla (Linux: xdg-open, Mac: open, Windows: start).
     */
    private void avaaTiedostoJarjestelmassa(Path path) {
        if (path == null || !Files.exists(path)) return;
        lblStatus.setText("Avataan oletusohjelmalla: " + path.getFileName());

        String os = System.getProperty("os.name", "").toLowerCase();
        try {
            if (os.contains("win")) {
                new ProcessBuilder("cmd.exe", "/c", "start", "", path.toAbsolutePath().toString()).start();
            } else if (os.contains("mac")) {
                new ProcessBuilder("open", path.toAbsolutePath().toString()).start();
            } else {
                new ProcessBuilder("xdg-open", path.toAbsolutePath().toString()).start();
            }
        } catch (Exception e) {
            DialogHelper.naytaVirhe("Avaaminen epäonnistui", "Tiedostoa ei voitu avata järjestelmän katseluohjelmalla: " + e.getMessage());
            lblStatus.setText("Virhe avattaessa tiedostoa katseluohjelmalla: " + e.getMessage());
        }
    }

    @FXML
    private void onEtsiEpub() {
        if (nykyinenTiedosto == null || !nykyinenTiedosto.isPdf()) {
            DialogHelper.naytaInfo("EPUB-haku", "EPUB-vastaavuuden haku on käytettävissä vain PDF-tiedostoille.");
            return;
        }

        List<Path> loydetyt = epubMatcher.etsiVastaavatEpubTiedostot(nykyinenTiedosto.getPath(), cbAlihakemistot.isSelected());
        if (loydetyt.isEmpty()) {
            DialogHelper.naytaInfo("EPUB-haku", "Vastaavaa .epub-tiedostoa ei löytynyt samalla nimellä tai hakemistosta.");
            lblStatus.setText("Ei löytynyt vastaavaa EPUB-tiedostoa.");
            return;
        }

        Path valittuEpub;
        if (loydetyt.size() == 1) {
            valittuEpub = loydetyt.get(0);
        } else {
            Optional<Path> valinta = DialogHelper.valitseEpubLista(loydetyt);
            if (valinta.isEmpty()) return;
            valittuEpub = valinta.get();
        }

        // Avataan EPUB-metatiedot vertailuun (ei automaattista kopiointia!)
        try {
            avattuEpubVertailuPolku = valittuEpub;
            DocumentMetadata meta = epubService.lueMetatiedot(valittuEpub);
            alkuperainenEpub = new DocumentMetadata(meta);

            latausKaynnissa = true;
            pendingEpubCharsetFix = false;
            taytaEpubKentat(meta);
            alkuperainenEpub = kerääEpubKentat();
            alkuperainenEpub.setDetectedCharset(meta.getDetectedCharset());
            lblEpubTiedosto.setText("Tiedosto: " + valittuEpub.getFileName());
            if (cbEpubCharset != null) {
                cbEpubCharset.setDisable(false);
                cbEpubCharset.getSelectionModel().select("Automaattinen");
            }
            paivitaEpubMerkistoVaroitus(meta.getDetectedCharset());
            asetaEpubPaneeliNakyvaksi(true);
            if (btnSuljeEpub != null) {
                btnSuljeEpub.setVisible(true);
                btnSuljeEpub.setManaged(true);
            }
            asetaPdfPaneelitNakyviksi(true);
            asetaPdfKentatAktiiviseksi(true);
            latausKaynnissa = false;
            paivitaMuutosTilat();

            lblStatus.setText("Vastaava EPUB löydetty ja avattu vertailuun: " + valittuEpub.getFileName());
            DialogHelper.naytaInfo("Vastaava EPUB avattu",
                    "EPUB '" + valittuEpub.getFileName() + "' metatiedot on tuotu näytölle vertailtavaksi.\n" +
                    "Voit käyttää kopiointipainikkeita siirtääksesi haluamasi tiedot.");
        } catch (Exception e) {
            DialogHelper.naytaVirhe("Virhe EPUB-luvussa", "EPUB-metatietojen luku epäonnistui: " + e.getMessage());
        }
    }

    @FXML
    private void onEtsiMetadataTekstista() {
        if (nykyinenTiedosto == null) return;

        try {
            boolean isPdf = nykyinenTiedosto.isPdf();
            DocumentMetadata nykyiset = isPdf ? kerääLowKentat() : kerääEpubKentat();
            List<ExtractedField> loydetyt = textExtractor.etsiMetatiedotTekstista(nykyinenTiedosto.getPath(), nykyiset);

            if (loydetyt.isEmpty()) {
                DialogHelper.naytaInfo("Metadata tekstistä", "Tiedoston tekstisisällöstä ei tunnistettu uusia metatietoja.");
                return;
            }

            Stage stage = (Stage) btnEtsiMetadataTekstista.getScene().getWindow();
            Optional<List<ExtractedField>> valitutOpt = MetadataExtractionDialog.nayta(
                    stage,
                    loydetyt,
                    isPdf ? "PDF" : "EPUB"
            );

            if (valitutOpt.isPresent() && !valitutOpt.get().isEmpty()) {
                List<ExtractedField> valitut = valitutOpt.get();
                for (ExtractedField f : valitut) {
                    asetaKenttaArvo(f.getKey(), f.getExtractedValue(), isPdf);
                }
                paivitaMuutosTilat();
                lblStatus.setText("Tekstistä poimitut metatiedot viety " + (isPdf ? "raaka data -kenttiin." : "EPUB-kenttiin."));
            }
        } catch (Exception e) {
            DialogHelper.naytaVirhe("Virhe tekstin haussa", "Metatietojen louhinta epäonnistui: " + e.getMessage());
        }
    }

    @FXML
    private void onHaeAiMetadataa() {
        if (nykyinenTiedosto == null) return;

        try {
            boolean isPdf = nykyinenTiedosto.isPdf();
            DocumentMetadata nykyiset = isPdf ? kerääLowKentat() : kerääEpubKentat();
            lblStatus.setText("Haetaan metatietoja tekoälyn (AI) avulla...");

            Stage stage = (Stage) btnHaeAiMetadataa.getScene().getWindow();
            List<ExtractedField> loydetyt = aiExtractor.etsiAiMetatiedot(stage, nykyinenTiedosto.getPath(), nykyiset);

            if (loydetyt == null || loydetyt.isEmpty()) {
                DialogHelper.naytaInfo("AI-metatiedot", "Tekoäly ei löytänyt tai erotellut uusia metatietoja tiedoston tekstistä.");
                lblStatus.setText("AI-metatietojen haku valmistui ilman uusia ehdotuksia.");
                return;
            }

            Optional<List<ExtractedField>> valitutOpt = MetadataExtractionDialog.nayta(
                    stage,
                    loydetyt,
                    isPdf ? "PDF (AI)" : "EPUB (AI)"
            );

            if (valitutOpt.isPresent() && !valitutOpt.get().isEmpty()) {
                List<ExtractedField> valitut = valitutOpt.get();
                for (ExtractedField f : valitut) {
                    asetaKenttaArvo(f.getKey(), f.getExtractedValue(), isPdf);
                }
                paivitaMuutosTilat();
                lblStatus.setText("Tekoälyn poimimat metatiedot viety " + (isPdf ? "raaka data -kenttiin." : "EPUB-kenttiin."));
            } else {
                lblStatus.setText("AI-metatietojen vienti peruutettu.");
            }
        } catch (Exception e) {
            DialogHelper.naytaVirhe("Virhe AI-haussa", "Tekoälypohjainen metatietojen haku epäonnistui: " + e.getMessage());
            lblStatus.setText("Virhe AI-metatietojen haussa: " + e.getMessage());
        }
    }

    @FXML
    private void onNaytaCalibreMeta() {
        if (nykyinenTiedosto == null || !nykyinenTiedosto.hasCalibreMetadata()) {
            DialogHelper.naytaInfo(I18n.get("calibre.dialog_title"),
                    "Valitulle tiedostolle ei löytynyt Calibre metadata.opf -tiedostoa.");
            return;
        }

        try {
            Path opfPath = nykyinenTiedosto.getCalibreOpfPath();
            DocumentMetadata calibreMeta = calibreService.lueMetatiedot(opfPath);
            boolean isPdf = nykyinenTiedosto.isPdf();
            DocumentMetadata currentPrimary = isPdf ? kerääLowKentat() : kerääEpubKentat();
            DocumentMetadata currentXmp = isPdf ? kerääXmpKentat() : null;

            Window owner = btnNaytaCalibreMeta != null && btnNaytaCalibreMeta.getScene() != null
                    ? btnNaytaCalibreMeta.getScene().getWindow()
                    : null;

            Optional<Map<String, String>> valitutOpt = CalibreMetadataDialog.nayta(
                    owner, opfPath, calibreMeta, currentPrimary, currentXmp, isPdf,
                    (key, value) -> {
                        asetaKenttaArvo(key, value, isPdf);
                        nykyinenTiedosto.setCalibreTransferPending(true);
                        paivitaMuutosTilat();
                        fileListView.refresh();
                        lblStatus.setText(I18n.get(isPdf ? "calibre.status_transferred_pdf" : "calibre.status_transferred_epub") + " (" + key + ")");
                    });

            if (valitutOpt.isPresent() && !valitutOpt.get().isEmpty()) {
                Map<String, String> valitut = valitutOpt.get();
                for (Map.Entry<String, String> entry : valitut.entrySet()) {
                    asetaKenttaArvo(entry.getKey(), entry.getValue(), isPdf);
                }
                nykyinenTiedosto.setCalibreTransferPending(true);
                paivitaMuutosTilat();
                fileListView.refresh();
                lblStatus.setText(I18n.get(isPdf ? "calibre.status_transferred_pdf" : "calibre.status_transferred_epub"));
            }
        } catch (Exception e) {
            DialogHelper.naytaVirhe("Virhe Calibre-metatiedoissa",
                    "Calibre metadata.opf -tiedoston luku epäonnistui: " + e.getMessage());
            lblStatus.setText("Virhe Calibre-metatietojen luvussa: " + e.getMessage());
        }
    }

    @FXML
    private void onNaytaOhje() {
        Window owner = btnOhje != null && btnOhje.getScene() != null ? btnOhje.getScene().getWindow() : null;
        HelpDialog.nayta(owner);
    }

    @FXML
    private void onVaihdaKieli() {
        I18n.Language valittu = cbKieli.getValue();
        if (valittu != null) {
            I18n.setCurrentLanguage(valittu);
            prefs.put(PREF_GUI_LANG, valittu.name());
            paivitaKieliasetukset();
        }
    }

    private void paivitaHakemistoLabel(String polku) {
        if (polku != null && !polku.isEmpty()) {
            lblHakemisto.setText(I18n.get("lbl.dir") + polku);
        } else {
            lblHakemisto.setText(I18n.get("lbl.dir") + I18n.get("lbl.dir_none"));
        }
    }

    private void paivitaTiedostoLabel(String tiedostonimi) {
        if (tiedostonimi != null && !tiedostonimi.isEmpty()) {
            lblTiedosto.setText(I18n.get("lbl.file") + tiedostonimi);
        } else {
            lblTiedosto.setText(I18n.get("lbl.file") + I18n.get("lbl.file_none"));
        }
    }

    private void paivitaTiedostojaLkmLabel() {
        lblTiedostojaLkm.setText(I18n.get("lbl.files_title") + " (" + tiedostot.size() + " " +
                (I18n.getCurrentLanguage() == I18n.Language.FI ? "kpl" : "items") + ")");
    }

    private void paivitaKieliasetukset() {
        // Yläpalkki
        btnAvaaTiedosto.setText(I18n.get("btn.open_file"));
        btnValitseHakemisto.setText(I18n.get("btn.select_dir"));
        cbAlihakemistot.setText(I18n.get("cb.subdirs"));
        btnEdellinen.setText(I18n.get("btn.prev"));
        btnSeuraava.setText(I18n.get("btn.next"));
        btnNimeaTiedosto.setText(I18n.get("btn.rename"));
        btnEtsiEpub.setText(I18n.get("btn.find_epub"));
        btnEtsiMetadataTekstista.setText(I18n.get("btn.extract_text"));
        btnHaeAiMetadataa.setText(I18n.get("btn.extract_ai"));
        if (btnNaytaCalibreMeta != null) {
            btnNaytaCalibreMeta.setText(I18n.get("btn.show_calibre_meta"));
            btnNaytaCalibreMeta.setTooltip(new Tooltip(I18n.get("calibre.dialog_title")));
        }
        btnOhje.setText(I18n.get("btn.help"));

        // Yläpalkin polkuinfot
        if (viimeisinHakemisto != null) {
            paivitaHakemistoLabel(viimeisinHakemisto.getAbsolutePath());
        } else {
            paivitaHakemistoLabel(null);
        }

        if (nykyinenTiedosto != null) {
            paivitaTiedostoLabel(nykyinenTiedosto.getFileName());
        } else {
            paivitaTiedostoLabel(null);
        }

        paivitaTiedostojaLkmLabel();

        // Kopiointipalkki
        btnKopioiXmlToLow.setText(I18n.get("btn.copy_xml_to_low"));
        btnKopioiLowToXml.setText(I18n.get("btn.copy_low_to_xml"));

        // Matalan tason paneeli
        if (lblLowPanelTitle != null) lblLowPanelTitle.setText(I18n.get("panel.low_title"));
        if (lblLowCharsetText != null) lblLowCharsetText.setText(I18n.get("lbl.charset"));
        btnKorjaaMerkisto.setText(I18n.get("btn.fix_charset"));
        btnTallennaLow.setText(I18n.get("btn.save_low"));

        if (lblLowTitleLabel != null) lblLowTitleLabel.setText(I18n.get("field.title"));
        if (lblLowAuthorLabel != null) lblLowAuthorLabel.setText(I18n.get("field.author"));
        if (lblLowPublisherLabel != null) lblLowPublisherLabel.setText(I18n.get("field.publisher"));
        if (lblLowSubjectLabel != null) lblLowSubjectLabel.setText(I18n.get("field.subject"));
        if (lblLowKeywordsLabel != null) lblLowKeywordsLabel.setText(I18n.get("field.keywords"));
        if (lblLowDateLabel != null) lblLowDateLabel.setText(I18n.get("field.date"));
        if (lblLowLanguageLabel != null) lblLowLanguageLabel.setText(I18n.get("field.language"));

        // XML-paneeli
        if (lblXmpPanelTitle != null) lblXmpPanelTitle.setText(I18n.get("panel.xmp_title"));
        if (lblXmpStandard != null) lblXmpStandard.setText(I18n.get("lbl.std_unicode"));
        btnTallennaXmp.setText(I18n.get("btn.save_xmp"));

        if (lblXmpTitleLabel != null) lblXmpTitleLabel.setText(I18n.get("field.title"));
        if (lblXmpAuthorLabel != null) lblXmpAuthorLabel.setText(I18n.get("field.author"));
        if (lblXmpPublisherLabel != null) lblXmpPublisherLabel.setText(I18n.get("field.publisher"));
        if (lblXmpSubjectLabel != null) lblXmpSubjectLabel.setText(I18n.get("field.subject"));
        if (lblXmpKeywordsLabel != null) lblXmpKeywordsLabel.setText(I18n.get("field.keywords"));
        if (lblXmpDateLabel != null) lblXmpDateLabel.setText(I18n.get("field.date"));
        if (lblXmpLanguageLabel != null) lblXmpLanguageLabel.setText(I18n.get("field.language"));

        // EPUB-paneeli
        if (lblEpubPanelTitle != null) lblEpubPanelTitle.setText(I18n.get("panel.epub_title"));
        if (lblEpubCharsetText != null) lblEpubCharsetText.setText(I18n.get("lbl.charset"));
        if (btnKorjaaEpubMerkisto != null) btnKorjaaEpubMerkisto.setText(I18n.get("btn.fix_charset"));
        if (btnSuljeEpub != null) btnSuljeEpub.setText(I18n.get("btn.close_epub"));
        btnTallennaEpub.setText(I18n.get("btn.save_epub"));

        if (lblEpubTitleLabel != null) lblEpubTitleLabel.setText(I18n.get("field.title"));
        if (lblEpubAuthorLabel != null) lblEpubAuthorLabel.setText(I18n.get("field.author"));
        if (lblEpubPublisherLabel != null) lblEpubPublisherLabel.setText(I18n.get("field.publisher"));
        if (lblEpubSubjectLabel != null) lblEpubSubjectLabel.setText(I18n.get("field.subject"));
        if (lblEpubKeywordsLabel != null) lblEpubKeywordsLabel.setText(I18n.get("field.keywords"));
        if (lblEpubDateLabel != null) lblEpubDateLabel.setText(I18n.get("field.date"));
        if (lblEpubLanguageLabel != null) lblEpubLanguageLabel.setText(I18n.get("field.language"));

        if (btnKopioiEpubToLow != null) btnKopioiEpubToLow.setText(I18n.get("btn.epub_to_low"));
        if (btnKopioiEpubToXmp != null) btnKopioiEpubToXmp.setText(I18n.get("btn.epub_to_xmp"));
        if (btnKopioiLowToEpub != null) btnKopioiLowToEpub.setText(I18n.get("btn.low_to_epub"));
        if (btnKopioiXmpToEpub != null) btnKopioiXmpToEpub.setText(I18n.get("btn.xmp_to_epub"));

        lblStatus.setText(I18n.get("status.ready"));
        if (fileListView != null) {
            fileListView.refresh();
        }
    }

    private void asetaKenttaArvo(String key, String value, boolean isPdf) {
        if (isPdf) {
            // PDF: raaka data kenttiin (matalan tason kentät)
            switch (key) {
                case "title" -> tfLowTitle.setText(value);
                case "author" -> tfLowAuthor.setText(value);
                case "publisher" -> tfLowPublisher.setText(value);
                case "subject" -> tfLowSubject.setText(value);
                case "keywords" -> tfLowKeywords.setText(value);
                case "date" -> tfLowDate.setText(value);
                case "language" -> tfLowLanguage.setText(value);
            }
        } else {
            // EPUB: omaan EPUB-kenttäryhmään
            switch (key) {
                case "title" -> tfEpubTitle.setText(value);
                case "author" -> tfEpubAuthor.setText(value);
                case "publisher" -> tfEpubPublisher.setText(value);
                case "subject" -> tfEpubSubject.setText(value);
                case "keywords" -> tfEpubKeywords.setText(value);
                case "date" -> tfEpubDate.setText(value);
                case "language" -> tfEpubLanguage.setText(value);
            }
        }
    }

    @FXML
    private void onSuljeEpubPanel() {
        suljeEpubPanelSisainen();
        paivitaMuutosTilat();
    }

    private void suljeEpubPanelSisainen() {
        pendingEpubCharsetFix = false;
        asetaEpubPaneeliNakyvaksi(false);
        avattuEpubVertailuPolku = null;
        tyhjennaEpubKentat();
        if (cbEpubCharset != null) {
            cbEpubCharset.setDisable(true);
        }
        if (boxEpubCharsetWarning != null) {
            boxEpubCharsetWarning.setVisible(false);
            boxEpubCharsetWarning.setManaged(false);
        }
        btnTallennaEpub.setDisable(true);
    }

    // Tallennustoiminnot
    @FXML
    private void onTallennaLow() {
        tallennaLowSisainen();
    }

    private boolean tallennaLowSisainen() {
        Path targetPdf = haeKohdePdfPolku();
        if (targetPdf == null) {
            DialogHelper.naytaInfo("Tallennus", "Ei avattua PDF-tiedostoa, johon matalan tason metatiedot voitaisiin tallentaa.");
            return false;
        }
        DocumentMetadata meta = kerääLowKentat();
        try {
            pdfService.tallennaMatalanTasonMetatiedot(targetPdf, meta);
            meta.setDetectedCharset("UTF-16BE");
            alkuperainenLow = new DocumentMetadata(meta);
            pendingCharsetFix = false;
            latausKaynnissa = true;
            cbLowCharset.getSelectionModel().select("Automaattinen");
            latausKaynnissa = false;
            lblLowCharset.setText("Tunnistettu: UTF-16BE");
            if (boxCharsetWarning != null) {
                boxCharsetWarning.setVisible(false);
                boxCharsetWarning.setManaged(false);
            }
            for (FileItem fi : tiedostot) {
                if (targetPdf.equals(fi.getPath())) {
                    fi.markCharsetResolved();
                    if (fi.isCalibreTransferPending()) {
                        fi.markCalibreResolved();
                    }
                } else if (fi.isEpub() && fi.hasCharsetError()) {
                    // Jos EPUB-rivi oli oranssina rinnakkaisen PDF:n merkistövian vuoksi, poistetaan oranssi kun PDF korjattiin eikä EPUBissa itsessään ole vikaa
                    Path matchingPdf = epubMatcher.etsiVastaavaPdfTiedosto(fi.getPath());
                    if (targetPdf.equals(matchingPdf) && !epubService.onkoMerkistovikaa(fi.getPath())) {
                        fi.markCharsetResolved();
                    }
                }
            }
            if (nykyinenTiedosto != null && nykyinenTiedosto.isPdf()) {
                nykyinenTiedosto.markCharsetResolved();
                if (nykyinenTiedosto.isCalibreTransferPending()) {
                    nykyinenTiedosto.markCalibreResolved();
                }
            } else if (nykyinenTiedosto != null && nykyinenTiedosto.isEpub() && targetPdf.equals(avattuPdfVertailuPolku)) {
                if (!epubService.onkoMerkistovikaa(nykyinenTiedosto.getPath())) {
                    nykyinenTiedosto.markCharsetResolved();
                }
            }
            fileListView.refresh();
            lblStatus.setText("Matalan tason PDF-metatiedot tallennettu tiedostoon " + targetPdf.getFileName() + " (UTF-16BE Unicode).");
            paivitaMuutosTilat();
            return true;
        } catch (Throwable e) {
            e.printStackTrace();
            String msg = e.getMessage() != null && !e.getMessage().isBlank() ? e.getMessage() : e.getClass().getName();
            DialogHelper.naytaVirhe("Tallennusvirhe", "Matalan tason metatietojen tallennus epäonnistui: " + msg);
            palautaAlkuperaisetLowKentat();
            lblStatus.setText("Matalan tason tallennus epäonnistui — kentät ja tila palautettu alkuperäiseen tilaan.");
            return false;
        }
    }

    private void palautaAlkuperaisetLowKentat() {
        pendingCharsetFix = false;
        if (nykyinenTiedosto != null) {
            nykyinenTiedosto.setCalibreTransferPending(false);
        }
        latausKaynnissa = true;
        taytaLowKentat(alkuperainenLow);
        cbLowCharset.getSelectionModel().select("Automaattinen");
        if (!alkuperainenLow.getDetectedCharset().isEmpty()) {
            lblLowCharset.setText("Tunnistettu: " + alkuperainenLow.getDetectedCharset());
        }
        paivitaMerkistoVaroitus(alkuperainenLow.getDetectedCharset());
        latausKaynnissa = false;
        paivitaMuutosTilat();
        fileListView.refresh();
    }

    @FXML
    private void onTallennaXmp() {
        tallennaXmpSisainen();
    }

    private boolean tallennaXmpSisainen() {
        Path targetPdf = haeKohdePdfPolku();
        if (targetPdf == null) {
            DialogHelper.naytaInfo("Tallennus", "Ei avattua PDF-tiedostoa, johon XML/XMP-metatiedot voitaisiin tallentaa.");
            return false;
        }
        DocumentMetadata meta = kerääXmpKentat();
        try {
            pdfService.tallennaXmpMetatiedot(targetPdf, meta);
            meta.setDetectedCharset(alkuperainenXmp.getDetectedCharset());
            alkuperainenXmp = new DocumentMetadata(meta);
            for (FileItem fi : tiedostot) {
                if (targetPdf.equals(fi.getPath()) && fi.isCalibreTransferPending()) {
                    fi.markCalibreResolved();
                }
            }
            if (nykyinenTiedosto != null && nykyinenTiedosto.isPdf() && nykyinenTiedosto.isCalibreTransferPending()) {
                nykyinenTiedosto.markCalibreResolved();
            }
            fileListView.refresh();
            lblStatus.setText("XML/XMP PDF-metatiedot tallennettu tiedostoon " + targetPdf.getFileName() + ".");
            paivitaMuutosTilat();
            return true;
        } catch (Throwable e) {
            e.printStackTrace();
            String msg = e.getMessage() != null && !e.getMessage().isBlank() ? e.getMessage() : e.getClass().getName();
            DialogHelper.naytaVirhe("Tallennusvirhe", "XML/XMP metatietojen tallennus epäonnistui: " + msg);
            palautaAlkuperaisetXmpKentat();
            lblStatus.setText("XML/XMP-tallennus epäonnistui — kentät ja tila palautettu alkuperäiseen tilaan.");
            return false;
        }
    }

    private void palautaAlkuperaisetXmpKentat() {
        if (nykyinenTiedosto != null) {
            nykyinenTiedosto.setCalibreTransferPending(false);
        }
        latausKaynnissa = true;
        taytaXmpKentat(alkuperainenXmp);
        latausKaynnissa = false;
        paivitaMuutosTilat();
        fileListView.refresh();
    }

    @FXML
    private void onTallennaEpub() {
        tallennaEpubSisainen();
    }

    private boolean tallennaEpubSisainen() {
        Path targetPath = haeKohdeEpubPolku();
        if (targetPath == null) {
            DialogHelper.naytaInfo("Tallennus", "Ei avattua EPUB-tiedostoa, johon metatiedot voitaisiin tallentaa.");
            return false;
        }

        DocumentMetadata meta = kerääEpubKentat();
        try {
            epubService.tallennaMetatiedot(targetPath, meta);
            boolean stillHasEpubError = epubService.onkoMerkistovikaa(targetPath);
            meta.setDetectedCharset(stillHasEpubError ? alkuperainenEpub.getDetectedCharset() : "UTF-8 (EPUB OPF)");
            alkuperainenEpub = new DocumentMetadata(meta);
            pendingEpubCharsetFix = false;
            latausKaynnissa = true;
            if (cbEpubCharset != null) {
                cbEpubCharset.getSelectionModel().select("Automaattinen");
            }
            latausKaynnissa = false;
            if (lblEpubCharset != null) {
                lblEpubCharset.setText("Tunnistettu: " + meta.getDetectedCharset());
            }
            paivitaEpubMerkistoVaroitus(meta.getDetectedCharset());

            Path pairedPdf = (nykyinenTiedosto != null && targetPath.equals(nykyinenTiedosto.getPath()) && avattuPdfVertailuPolku != null)
                    ? avattuPdfVertailuPolku
                    : epubMatcher.etsiVastaavaPdfTiedosto(targetPath);
            boolean pairedPdfStillHasError = pairedPdf != null && tarkistaPdfMerkistovika(pairedPdf);
            boolean stillHasAnyRowCharsetError = stillHasEpubError || pairedPdfStillHasError;

            for (FileItem fi : tiedostot) {
                if (targetPath.equals(fi.getPath())) {
                    if (!stillHasAnyRowCharsetError) {
                        fi.markCharsetResolved();
                    }
                    if (fi.isCalibreTransferPending()) {
                        fi.markCalibreResolved();
                    }
                }
            }
            if (nykyinenTiedosto != null && nykyinenTiedosto.isEpub()) {
                if (!stillHasAnyRowCharsetError) {
                    nykyinenTiedosto.markCharsetResolved();
                }
                if (nykyinenTiedosto.isCalibreTransferPending()) {
                    nykyinenTiedosto.markCalibreResolved();
                }
            }
            if (!stillHasEpubError) {
                lblEpubTiedosto.setText("Tiedosto: " + targetPath.getFileName());
            }
            fileListView.refresh();
            lblStatus.setText("EPUB-metatiedot tallennettu tiedostoon: " + targetPath.getFileName() + " (UTF-8 Unicode).");
            paivitaMuutosTilat();
            return true;
        } catch (Throwable e) {
            e.printStackTrace();
            String msg = e.getMessage() != null && !e.getMessage().isBlank() ? e.getMessage() : e.getClass().getName();
            DialogHelper.naytaVirhe("Tallennusvirhe", "EPUB-metatietojen tallennus epäonnistui: " + msg);
            palautaAlkuperaisetEpubKentat();
            lblStatus.setText("EPUB-tallennus epäonnistui — kentät ja tila palautettu alkuperäiseen tilaan.");
            return false;
        }
    }

    private void palautaAlkuperaisetEpubKentat() {
        pendingEpubCharsetFix = false;
        if (nykyinenTiedosto != null) {
            nykyinenTiedosto.setCalibreTransferPending(false);
        }
        latausKaynnissa = true;
        taytaEpubKentat(alkuperainenEpub);
        if (cbEpubCharset != null) {
            cbEpubCharset.getSelectionModel().select("Automaattinen");
        }
        latausKaynnissa = false;
        paivitaEpubMerkistoVaroitus(alkuperainenEpub.getDetectedCharset());
        paivitaMuutosTilat();
        fileListView.refresh();
    }

    // Kopioinnit kenttäryhmien välillä
    @FXML
    private void onKopioiXmlToLow() {
        DocumentMetadata xmp = kerääXmpKentat();
        taytaLowKentat(xmp);
        paivitaMuutosTilat();
        lblStatus.setText("Kopioitu tiedot XML-kentistä matalan tason kenttiin.");
    }

    @FXML
    private void onKopioiLowToXml() {
        DocumentMetadata low = kerääLowKentat();
        taytaXmpKentat(low);
        paivitaMuutosTilat();
        lblStatus.setText("Kopioitu tiedot matalan tason kentistä XML-kenttiin.");
    }

    @FXML
    private void onKopioiEpubToLow() {
        if (haeKohdePdfPolku() == null) return;
        DocumentMetadata epub = kerääEpubKentat();
        taytaLowKentat(epub);
        paivitaMuutosTilat();
        lblStatus.setText("Kopioitu tiedot EPUB-kentistä PDF:n matalan tason kenttiin.");
    }

    @FXML
    private void onKopioiEpubToXmp() {
        if (haeKohdePdfPolku() == null) return;
        DocumentMetadata epub = kerääEpubKentat();
        taytaXmpKentat(epub);
        paivitaMuutosTilat();
        lblStatus.setText("Kopioitu tiedot EPUB-kentistä PDF:n XML-kenttiin.");
    }

    @FXML
    private void onKopioiLowToEpub() {
        if (haeKohdeEpubPolku() == null) return;
        DocumentMetadata low = kerääLowKentat();
        taytaEpubKentat(low);
        paivitaMuutosTilat();
        lblStatus.setText("Kopioitu tiedot PDF:n matalan tason kentistä EPUB-kenttiin.");
    }

    @FXML
    private void onKopioiXmpToEpub() {
        if (haeKohdeEpubPolku() == null) return;
        DocumentMetadata xmp = kerääXmpKentat();
        taytaEpubKentat(xmp);
        paivitaMuutosTilat();
        lblStatus.setText("Kopioitu tiedot PDF:n XML-kentistä EPUB-kenttiin.");
    }

    // Kenttäkohtaiset kopioinnit matala taso -> XML
    @FXML
    private void onKopioiLowTitleToXmp() {
        tfXmpTitle.setText(tfLowTitle.getText());
        paivitaMuutosTilat();
        lblStatus.setText("Otsikko kopioitu matalalta tasolta XML-kenttään.");
    }

    @FXML
    private void onKopioiLowAuthorToXmp() {
        tfXmpAuthor.setText(tfLowAuthor.getText());
        paivitaMuutosTilat();
        lblStatus.setText("Tekijä kopioitu matalalta tasolta XML-kenttään.");
    }

    @FXML
    private void onKopioiLowPublisherToXmp() {
        tfXmpPublisher.setText(tfLowPublisher.getText());
        paivitaMuutosTilat();
        lblStatus.setText("Kustantaja kopioitu matalalta tasolta XML-kenttään.");
    }

    @FXML
    private void onKopioiLowSubjectToXmp() {
        tfXmpSubject.setText(tfLowSubject.getText());
        paivitaMuutosTilat();
        lblStatus.setText("Aihe kopioitu matalalta tasolta XML-kenttään.");
    }

    @FXML
    private void onKopioiLowKeywordsToXmp() {
        tfXmpKeywords.setText(tfLowKeywords.getText());
        paivitaMuutosTilat();
        lblStatus.setText("Avainsanat kopioitu matalalta tasolta XML-kenttään.");
    }

    @FXML
    private void onKopioiLowDateToXmp() {
        tfXmpDate.setText(tfLowDate.getText());
        paivitaMuutosTilat();
        lblStatus.setText("Päiväys kopioitu matalalta tasolta XML-kenttään.");
    }

    @FXML
    private void onKopioiLowLanguageToXmp() {
        tfXmpLanguage.setText(tfLowLanguage.getText());
        paivitaMuutosTilat();
        lblStatus.setText("Kieli kopioitu matalalta tasolta XML-kenttään.");
    }

    // Kenttäkohtaiset kopioinnit XML -> matala taso
    @FXML
    private void onKopioiXmpTitleToLow() {
        tfLowTitle.setText(tfXmpTitle.getText());
        paivitaMuutosTilat();
        lblStatus.setText("Otsikko kopioitu XML-kentästä matalan tason kenttään.");
    }

    @FXML
    private void onKopioiXmpAuthorToLow() {
        tfLowAuthor.setText(tfXmpAuthor.getText());
        paivitaMuutosTilat();
        lblStatus.setText("Tekijä kopioitu XML-kentästä matalan tason kenttään.");
    }

    @FXML
    private void onKopioiXmpPublisherToLow() {
        tfLowPublisher.setText(tfXmpPublisher.getText());
        paivitaMuutosTilat();
        lblStatus.setText("Kustantaja kopioitu XML-kentästä matalan tason kenttään.");
    }

    @FXML
    private void onKopioiXmpSubjectToLow() {
        tfLowSubject.setText(tfXmpSubject.getText());
        paivitaMuutosTilat();
        lblStatus.setText("Aihe kopioitu XML-kentästä matalan tason kenttään.");
    }

    @FXML
    private void onKopioiXmpKeywordsToLow() {
        tfLowKeywords.setText(tfXmpKeywords.getText());
        paivitaMuutosTilat();
        lblStatus.setText("Avainsanat kopioitu XML-kentästä matalan tason kenttään.");
    }

    @FXML
    private void onKopioiXmpDateToLow() {
        tfLowDate.setText(tfXmpDate.getText());
        paivitaMuutosTilat();
        lblStatus.setText("Päiväys kopioitu XML-kentästä matalan tason kenttään.");
    }

    @FXML
    private void onKopioiXmpLanguageToLow() {
        tfLowLanguage.setText(tfXmpLanguage.getText());
        paivitaMuutosTilat();
        lblStatus.setText("Kieli kopioitu XML-kentästä matalan tason kenttään.");
    }

    private void paivitaKenttaSiirtoPainikkeet(boolean enabled) {
        Button[] buttons = {
            btnLowTitleToXmp, btnLowAuthorToXmp, btnLowPublisherToXmp,
            btnLowSubjectToXmp, btnLowKeywordsToXmp, btnLowDateToXmp, btnLowLanguageToXmp,
            btnXmpTitleToLow, btnXmpAuthorToLow, btnXmpPublisherToLow,
            btnXmpSubjectToLow, btnXmpKeywordsToLow, btnXmpDateToLow, btnXmpLanguageToLow
        };
        for (Button btn : buttons) {
            if (btn != null) {
                btn.setDisable(!enabled);
            }
        }
    }

    // Apumetodit kenttien lukemiseen ja asettamiseen
    private DocumentMetadata kerääLowKentat() {
        DocumentMetadata m = new DocumentMetadata();
        m.setTitle(tfLowTitle.getText().trim());
        m.setAuthor(tfLowAuthor.getText().trim());
        m.setPublisher(tfLowPublisher.getText().trim());
        m.setSubject(tfLowSubject.getText().trim());
        m.setKeywords(tfLowKeywords.getText().trim());
        m.setDate(tfLowDate.getText().trim());
        m.setLanguage(tfLowLanguage.getText().trim());
        return m;
    }

    private DocumentMetadata kerääXmpKentat() {
        DocumentMetadata m = new DocumentMetadata();
        m.setTitle(tfXmpTitle.getText().trim());
        m.setAuthor(tfXmpAuthor.getText().trim());
        m.setPublisher(tfXmpPublisher.getText().trim());
        m.setSubject(tfXmpSubject.getText().trim());
        m.setKeywords(tfXmpKeywords.getText().trim());
        m.setDate(tfXmpDate.getText().trim());
        m.setLanguage(tfXmpLanguage.getText().trim());
        return m;
    }

    private DocumentMetadata kerääEpubKentat() {
        DocumentMetadata m = new DocumentMetadata();
        m.setTitle(tfEpubTitle.getText().trim());
        m.setAuthor(tfEpubAuthor.getText().trim());
        m.setPublisher(tfEpubPublisher.getText().trim());
        m.setSubject(tfEpubSubject.getText().trim());
        m.setKeywords(tfEpubKeywords.getText().trim());
        m.setDate(tfEpubDate.getText().trim());
        m.setLanguage(tfEpubLanguage.getText().trim());
        return m;
    }

    private void taytaLowKentat(DocumentMetadata m) {
        tfLowTitle.setText(m.getTitle());
        tfLowAuthor.setText(m.getAuthor());
        tfLowPublisher.setText(m.getPublisher());
        tfLowSubject.setText(m.getSubject());
        tfLowKeywords.setText(m.getKeywords());
        tfLowDate.setText(m.getDate());
        tfLowLanguage.setText(m.getLanguage());
        if (!m.getDetectedCharset().isEmpty()) {
            lblLowCharset.setText("Tunnistettu: " + m.getDetectedCharset());
        }
    }

    @FXML
    private void onValitseMerkisto() {
        Path targetPdf = haeKohdePdfPolku();
        if (latausKaynnissa || targetPdf == null) return;
        String valittu = cbLowCharset.getValue();
        if (valittu == null) return;

        try {
            DocumentMetadata uusiLow = pdfService.lueMatalanTasonMetatiedot(targetPdf, valittu);
            latausKaynnissa = true;
            taytaLowKentat(uusiLow);
            latausKaynnissa = false;

            paivitaMerkistoVaroitus(uusiLow.getDetectedCharset());
            paivitaMuutosTilat();
            lblStatus.setText("Matalan tason metatiedot purettu merkistöllä: " + valittu);
        } catch (Exception e) {
            DialogHelper.naytaVirhe("Merkistövirhe", "Metatietojen uudelleendekoodaus epäonnistui: " + e.getMessage());
        }
    }

    @FXML
    private void onKorjaaMerkisto() {
        Path targetPdf = haeKohdePdfPolku();
        if (targetPdf == null) return;

        latausKaynnissa = true;
        tfLowTitle.setText(CharsetFixerService.siistiTeksti(CharsetFixerService.korjaaMojibake(tfLowTitle.getText())));
        tfLowAuthor.setText(CharsetFixerService.siistiTeksti(CharsetFixerService.korjaaMojibake(tfLowAuthor.getText())));
        tfLowPublisher.setText(CharsetFixerService.siistiTeksti(CharsetFixerService.korjaaMojibake(tfLowPublisher.getText())));
        tfLowSubject.setText(CharsetFixerService.siistiTeksti(CharsetFixerService.korjaaMojibake(tfLowSubject.getText())));
        tfLowKeywords.setText(CharsetFixerService.siistiTeksti(CharsetFixerService.korjaaMojibake(tfLowKeywords.getText())));
        tfLowDate.setText(CharsetFixerService.siistiTeksti(tfLowDate.getText()));
        tfLowLanguage.setText(CharsetFixerService.siistiTeksti(tfLowLanguage.getText()));
        latausKaynnissa = false;

        pendingCharsetFix = true;
        String origCharset = alkuperainenLow.getDetectedCharset().isEmpty() ? "-" : alkuperainenLow.getDetectedCharset();
        lblLowCharset.setText("Tunnistettu: " + origCharset + " (odottaa tallennusta -> UTF-16BE)");

        paivitaMuutosTilat();
        fileListView.refresh();
        lblStatus.setText("Merkistö valmisteltu Unicode-muotoon. Tallenna tiedosto painikkeella 'Tallenna PDF (Matala taso)'.");
    }

    private void paivitaMerkistoVaroitus(String charsetName) {
        if (charsetName == null || charsetName.isEmpty() || haeKohdePdfPolku() == null) {
            if (boxCharsetWarning != null) {
                boxCharsetWarning.setVisible(false);
                boxCharsetWarning.setManaged(false);
            }
            return;
        }

        String upper = charsetName.toUpperCase();
        boolean onStandardiUtf = upper.contains("UTF-8") || upper.contains("UTF-16");
        boolean onVierasMerkisto = upper.contains("WINDOWS") || upper.contains("ISO-8859");

        if (!onStandardiUtf || onVierasMerkisto) {
            lblCharsetWarning.setText("⚠️ Huom: Alkuperäinen merkistö on " + charsetName + " (ei-standardi). Korjaa merkistö UTF:ksi tai siirrä XML-paneeliin.");
            if (boxCharsetWarning != null) {
                boxCharsetWarning.setVisible(true);
                boxCharsetWarning.setManaged(true);
            }
        } else {
            if (boxCharsetWarning != null) {
                boxCharsetWarning.setVisible(false);
                boxCharsetWarning.setManaged(false);
            }
        }
    }

    private void taytaXmpKentat(DocumentMetadata m) {
        tfXmpTitle.setText(m.getTitle());
        tfXmpAuthor.setText(m.getAuthor());
        tfXmpPublisher.setText(m.getPublisher());
        tfXmpSubject.setText(m.getSubject());
        tfXmpKeywords.setText(m.getKeywords());
        tfXmpDate.setText(m.getDate());
        tfXmpLanguage.setText(m.getLanguage());
        if (!m.getDetectedCharset().isEmpty()) {
            lblXmpCharset.setText("Merkistö: " + m.getDetectedCharset());
        }
    }

    @FXML
    private void onValitseEpubMerkisto() {
        Path targetEpub = haeKohdeEpubPolku();
        if (latausKaynnissa || targetEpub == null || cbEpubCharset == null) return;
        String valittu = cbEpubCharset.getValue();
        if (valittu == null) return;

        try {
            DocumentMetadata uusiEpub = epubService.lueMetatiedot(targetEpub, valittu);
            latausKaynnissa = true;
            taytaEpubKentat(uusiEpub);
            latausKaynnissa = false;

            paivitaEpubMerkistoVaroitus(uusiEpub.getDetectedCharset());
            paivitaMuutosTilat();
            lblStatus.setText("EPUB-metatiedot purettu merkistöllä: " + valittu);
        } catch (Exception e) {
            DialogHelper.naytaVirhe("Merkistövirhe", "EPUB-metatietojen uudelleendekoodaus epäonnistui: " + e.getMessage());
        }
    }

    @FXML
    private void onKorjaaEpubMerkisto() {
        Path targetEpub = haeKohdeEpubPolku();
        if (targetEpub == null) return;

        latausKaynnissa = true;
        tfEpubTitle.setText(CharsetFixerService.siistiTeksti(CharsetFixerService.korjaaMojibake(tfEpubTitle.getText())));
        tfEpubAuthor.setText(CharsetFixerService.siistiTeksti(CharsetFixerService.korjaaMojibake(tfEpubAuthor.getText())));
        tfEpubPublisher.setText(CharsetFixerService.siistiTeksti(CharsetFixerService.korjaaMojibake(tfEpubPublisher.getText())));
        tfEpubSubject.setText(CharsetFixerService.siistiTeksti(CharsetFixerService.korjaaMojibake(tfEpubSubject.getText())));
        tfEpubKeywords.setText(CharsetFixerService.siistiTeksti(CharsetFixerService.korjaaMojibake(tfEpubKeywords.getText())));
        tfEpubDate.setText(CharsetFixerService.siistiTeksti(tfEpubDate.getText()));
        tfEpubLanguage.setText(CharsetFixerService.siistiTeksti(tfEpubLanguage.getText()));
        latausKaynnissa = false;

        pendingEpubCharsetFix = true;
        String origCharset = alkuperainenEpub.getDetectedCharset().isEmpty() ? "-" : alkuperainenEpub.getDetectedCharset();
        if (lblEpubCharset != null) {
            lblEpubCharset.setText("Tunnistettu: " + origCharset + " (odottaa tallennusta -> UTF-8)");
        }

        paivitaMuutosTilat();
        fileListView.refresh();
        lblStatus.setText("EPUB-merkistö valmisteltu Unicode-muotoon. Tallenna tiedosto painikkeella 'Tallenna EPUB-tiedostoon'.");
    }

    private void paivitaEpubMerkistoVaroitus(String charsetName) {
        if (charsetName == null || charsetName.isEmpty() || haeKohdeEpubPolku() == null) {
            if (boxEpubCharsetWarning != null) {
                boxEpubCharsetWarning.setVisible(false);
                boxEpubCharsetWarning.setManaged(false);
            }
            return;
        }

        String upper = charsetName.toUpperCase();
        boolean onStandardiUtf = upper.contains("UTF-8") || upper.contains("UTF-16");
        boolean onVierasMerkisto = upper.contains("WINDOWS") || upper.contains("ISO-8859") || upper.contains("MOJIBAKE");

        if (!onStandardiUtf || onVierasMerkisto) {
            if (lblEpubCharsetWarning != null) {
                lblEpubCharsetWarning.setText("⚠️ Huom: Alkuperäinen merkistö on " + charsetName + " (ei-standardi). Korjaa merkistö UTF:ksi ja tallenna EPUB.");
            }
            if (boxEpubCharsetWarning != null) {
                boxEpubCharsetWarning.setVisible(true);
                boxEpubCharsetWarning.setManaged(true);
            }
        } else {
            if (boxEpubCharsetWarning != null) {
                boxEpubCharsetWarning.setVisible(false);
                boxEpubCharsetWarning.setManaged(false);
            }
        }
    }

    private void taytaEpubKentat(DocumentMetadata m) {
        tfEpubTitle.setText(m.getTitle());
        tfEpubAuthor.setText(m.getAuthor());
        tfEpubPublisher.setText(m.getPublisher());
        tfEpubSubject.setText(m.getSubject());
        tfEpubKeywords.setText(m.getKeywords());
        tfEpubDate.setText(m.getDate());
        tfEpubLanguage.setText(m.getLanguage());
        if (lblEpubCharset != null && !m.getDetectedCharset().isEmpty()) {
            lblEpubCharset.setText("Tunnistettu: " + m.getDetectedCharset());
        }
    }

    private void tyhjennaKentat() {
        pendingCharsetFix = false;
        pendingEpubCharsetFix = false;
        avattuPdfVertailuPolku = null;
        avattuEpubVertailuPolku = null;
        alkuperainenLow = new DocumentMetadata();
        alkuperainenXmp = new DocumentMetadata();
        alkuperainenEpub = new DocumentMetadata();
        tyhjennaLowKentat();
        tyhjennaXmpKentat();
        tyhjennaEpubKentat();
        suljeEpubPanelSisainen();
        asetaPdfPaneelitNakyviksi(true);
        asetaPdfKentatAktiiviseksi(false);
        paivitaTiedostoLabel(null);
        btnEtsiEpub.setDisable(true);
        btnEtsiMetadataTekstista.setDisable(true);
        btnHaeAiMetadataa.setDisable(true);
        if (btnNaytaCalibreMeta != null) btnNaytaCalibreMeta.setDisable(true);
        btnNimeaTiedosto.setDisable(true);
        btnKopioiXmlToLow.setDisable(true);
        btnKopioiLowToXml.setDisable(true);
    }

    private void tyhjennaLowKentat() {
        tfLowTitle.clear();
        tfLowAuthor.clear();
        tfLowPublisher.clear();
        tfLowSubject.clear();
        tfLowKeywords.clear();
        tfLowDate.clear();
        tfLowLanguage.clear();
        lblLowCharset.setText("Merkistö: -");
        btnTallennaLow.setDisable(true);
    }

    private void tyhjennaXmpKentat() {
        tfXmpTitle.clear();
        tfXmpAuthor.clear();
        tfXmpPublisher.clear();
        tfXmpSubject.clear();
        tfXmpKeywords.clear();
        tfXmpDate.clear();
        tfXmpLanguage.clear();
        lblXmpCharset.setText("Merkistö: UTF-8 (XMP)");
        btnTallennaXmp.setDisable(true);
    }

    private void tyhjennaEpubKentat() {
        tfEpubTitle.clear();
        tfEpubAuthor.clear();
        tfEpubPublisher.clear();
        tfEpubSubject.clear();
        tfEpubKeywords.clear();
        tfEpubDate.clear();
        tfEpubLanguage.clear();
        lblEpubTiedosto.setText("Tiedosto: -");
        if (lblEpubCharset != null) {
            lblEpubCharset.setText("Tunnistettu: -");
        }
        btnTallennaEpub.setDisable(true);
    }
}
