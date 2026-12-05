package com.metait.modpdfmeta.util;

import com.metait.modpdfmeta.model.DocumentMetadata;
import com.metait.modpdfmeta.service.CalibreMetadataService;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;

/**
 * Dialogi Calibre-kirjakansion metadata.opf-tiedoston tietojen tarkasteluun ja siirtämiseen.
 * Tukee sekä valittujen kenttien massasiirtoa että yksittäisen kentän välitöntä siirtopainiketta.
 */
public class CalibreMetadataDialog {

    public static Optional<Map<String, String>> nayta(
            Window owner,
            Path opfPath,
            DocumentMetadata calibreMeta,
            DocumentMetadata currentPrimaryMeta,
            DocumentMetadata currentXmpMeta,
            boolean isPdf) {
        return nayta(owner, opfPath, calibreMeta, currentPrimaryMeta, currentXmpMeta, isPdf, null);
    }

    public static Optional<Map<String, String>> nayta(
            Window owner,
            Path opfPath,
            DocumentMetadata calibreMeta,
            DocumentMetadata currentPrimaryMeta,
            DocumentMetadata currentXmpMeta,
            boolean isPdf,
            BiConsumer<String, String> onSingleFieldTransfer) {

        Dialog<Map<String, String>> dialog = new Dialog<>();
        dialog.setTitle(I18n.get("calibre.dialog_title"));
        dialog.initOwner(owner);
        dialog.setResizable(true);

        var cssResource = CalibreMetadataDialog.class.getResource("/com/metait/modpdfmeta/dark-theme.css");
        if (cssResource != null) {
            dialog.getDialogPane().getStylesheets().add(cssResource.toExternalForm());
        }

        String headerBase = isPdf ? I18n.get("calibre.dialog_header_pdf") : I18n.get("calibre.dialog_header_epub");
        String pathInfo = opfPath != null ? "\n" + opfPath.toAbsolutePath() : "";
        dialog.setHeaderText(headerBase + pathInfo);

        GridPane grid = new GridPane();
        grid.setHgap(12.0);
        grid.setVgap(10.0);
        grid.setPadding(new Insets(15, 15, 15, 15));

        Label hSelect = new Label(I18n.get("calibre.col_select"));
        hSelect.setStyle("-fx-font-weight: bold;");
        Label hField = new Label(I18n.get("calibre.col_field"));
        hField.setStyle("-fx-font-weight: bold;");
        Label hCurrent = new Label(isPdf ? I18n.get("calibre.col_current_pdf") : I18n.get("calibre.col_current_epub"));
        hCurrent.setStyle("-fx-font-weight: bold;");
        Label hCalibre = new Label(I18n.get("calibre.col_calibre"));
        hCalibre.setStyle("-fx-font-weight: bold;");
        Label hAction = new Label(I18n.get("calibre.col_action"));
        hAction.setStyle("-fx-font-weight: bold;");

        grid.add(hSelect, 0, 0);
        grid.add(hField, 1, 0);
        grid.add(hCurrent, 2, 0);
        grid.add(hCalibre, 3, 0);
        grid.add(hAction, 4, 0);

        DocumentMetadata prim = currentPrimaryMeta != null ? currentPrimaryMeta : new DocumentMetadata();
        DocumentMetadata xmp = currentXmpMeta != null ? currentXmpMeta : new DocumentMetadata();
        DocumentMetadata cal = calibreMeta != null ? calibreMeta : new DocumentMetadata();

        List<FieldSpec> specs = List.of(
                new FieldSpec("title", I18n.get("field.title"), cal.getTitle(), prim.getTitle(), xmp.getTitle(), false, false),
                new FieldSpec("author", I18n.get("field.author"), cal.getAuthor(), prim.getAuthor(), xmp.getAuthor(), false, false),
                new FieldSpec("publisher", I18n.get("field.publisher"), cal.getPublisher(), prim.getPublisher(), xmp.getPublisher(), false, false),
                new FieldSpec("subject", I18n.get("field.subject"), cal.getSubject(), prim.getSubject(), xmp.getSubject(), false, false),
                new FieldSpec("keywords", I18n.get("field.keywords"), cal.getKeywords(), prim.getKeywords(), xmp.getKeywords(), false, false),
                new FieldSpec("date", I18n.get("field.date"), cal.getDate(), prim.getDate(), xmp.getDate(), true, false),
                new FieldSpec("language", I18n.get("field.language"), cal.getLanguage(), prim.getLanguage(), xmp.getLanguage(), false, true)
        );

        String fieldBtnLabel = I18n.get("calibre.btn_transfer_field");
        String fieldBtnDoneLabel = I18n.get("calibre.btn_transfer_field_done");
        String fieldBtnTooltip = isPdf
                ? I18n.get("calibre.tooltip_transfer_field_pdf")
                : I18n.get("calibre.tooltip_transfer_field_epub");

        List<RowControls> rows = new ArrayList<>();
        int rowIndex = 1;

        for (FieldSpec spec : specs) {
            boolean hasCalibreValue = spec.calibreVal != null && !spec.calibreVal.trim().isEmpty();
            boolean differsFromPrimary = differs(spec.calibreVal, spec.primaryVal, spec.isDate, spec.isLang);
            boolean differsFromXmp = isPdf && differs(spec.calibreVal, spec.xmpVal, spec.isDate, spec.isLang);
            boolean anyDiff = differsFromPrimary || differsFromXmp;

            CheckBox cb = new CheckBox();
            cb.setSelected(hasCalibreValue);

            Label lblField = new Label(spec.label);
            lblField.setMinWidth(125);

            String currentSummary = formatCurrentValue(spec.primaryVal, spec.xmpVal, isPdf);
            Label lblCurrent = new Label(currentSummary);
            lblCurrent.setMaxWidth(240);
            lblCurrent.setWrapText(true);
            if (anyDiff) {
                lblCurrent.setStyle("-fx-text-fill: #ffb86c;");
            } else if (hasCalibreValue) {
                lblCurrent.setStyle("-fx-text-fill: #50fa7b;");
            } else {
                lblCurrent.setStyle("-fx-text-fill: #98c1d9; -fx-font-style: italic;");
            }

            TextField tfCalibre = new TextField(spec.calibreVal != null ? spec.calibreVal : "");
            tfCalibre.setMinWidth(280);
            GridPane.setHgrow(tfCalibre, Priority.ALWAYS);

            Button btnSingle = new Button(fieldBtnLabel);
            btnSingle.getStyleClass().add("calibre-field-button");
            btnSingle.setMinWidth(95);
            btnSingle.setTooltip(new Tooltip(fieldBtnTooltip));
            btnSingle.setDisable(!hasCalibreValue);

            tfCalibre.textProperty().addListener((obs, o, n) -> {
                boolean hasText = n != null && !n.trim().isEmpty();
                btnSingle.setDisable(!hasText);
                btnSingle.setText(fieldBtnLabel);
                btnSingle.getStyleClass().remove("calibre-field-button-done");
                if (!btnSingle.getStyleClass().contains("calibre-field-button")) {
                    btnSingle.getStyleClass().add("calibre-field-button");
                }
                if (hasText && !cb.isSelected()) {
                    cb.setSelected(true);
                }
            });

            btnSingle.setOnAction(e -> {
                String val = tfCalibre.getText().trim();
                if (onSingleFieldTransfer != null) {
                    onSingleFieldTransfer.accept(spec.key, val);
                    lblCurrent.setText(formatCurrentValue(val, spec.xmpVal, isPdf));
                    lblCurrent.setStyle("-fx-text-fill: #50fa7b;");
                    cb.setSelected(false);
                    btnSingle.setText(fieldBtnDoneLabel);
                    btnSingle.getStyleClass().remove("calibre-field-button");
                    if (!btnSingle.getStyleClass().contains("calibre-field-button-done")) {
                        btnSingle.getStyleClass().add("calibre-field-button-done");
                    }
                } else {
                    Map<String, String> singleResult = new LinkedHashMap<>();
                    singleResult.put(spec.key, val);
                    dialog.setResult(singleResult);
                    dialog.close();
                }
            });

            grid.add(cb, 0, rowIndex);
            grid.add(lblField, 1, rowIndex);
            grid.add(lblCurrent, 2, rowIndex);
            grid.add(tfCalibre, 3, rowIndex);
            grid.add(btnSingle, 4, rowIndex);

            rows.add(new RowControls(spec.key, cb, tfCalibre));
            rowIndex++;
        }

        VBox content = new VBox(10.0, grid);
        dialog.getDialogPane().setContent(content);

        String transferLabel = isPdf
                ? I18n.get("calibre.btn_transfer_pdf")
                : I18n.get("calibre.btn_transfer_epub");
        ButtonType btnTransfer = new ButtonType(transferLabel, ButtonBar.ButtonData.OK_DONE);
        ButtonType btnCancel = ButtonType.CANCEL;
        dialog.getDialogPane().getButtonTypes().addAll(btnTransfer, btnCancel);

        var transferNode = dialog.getDialogPane().lookupButton(btnTransfer);
        if (transferNode != null) {
            transferNode.getStyleClass().add("calibre-button");
        }

        dialog.setResultConverter(btn -> {
            if (btn == btnTransfer) {
                Map<String, String> result = new LinkedHashMap<>();
                for (RowControls r : rows) {
                    if (r.cb.isSelected()) {
                        result.put(r.key, r.tf.getText().trim());
                    }
                }
                return result;
            }
            return null;
        });

        return dialog.showAndWait();
    }

    private static boolean differs(String calibreVal, String targetVal, boolean isDate, boolean isLang) {
        if (isDate) return CalibreMetadataService.paivaysEroaa(calibreVal, targetVal);
        if (isLang) return CalibreMetadataService.kieliEroaa(calibreVal, targetVal);
        return CalibreMetadataService.kenttaEroaa(calibreVal, targetVal);
    }

    private static String formatCurrentValue(String primaryVal, String xmpVal, boolean isPdf) {
        String p = (primaryVal == null || primaryVal.trim().isEmpty()) ? "(tyhjä)" : primaryVal.trim();
        if (!isPdf) {
            return p;
        }
        String x = (xmpVal == null || xmpVal.trim().isEmpty()) ? "(tyhjä)" : xmpVal.trim();
        if (p.equals(x)) {
            return p;
        }
        return "Raw: " + p + "\nXML: " + x;
    }

    private static class FieldSpec {
        final String key;
        final String label;
        final String calibreVal;
        final String primaryVal;
        final String xmpVal;
        final boolean isDate;
        final boolean isLang;

        FieldSpec(String key, String label, String calibreVal, String primaryVal, String xmpVal, boolean isDate, boolean isLang) {
            this.key = key;
            this.label = label;
            this.calibreVal = calibreVal;
            this.primaryVal = primaryVal;
            this.xmpVal = xmpVal;
            this.isDate = isDate;
            this.isLang = isLang;
        }
    }

    private static class RowControls {
        final String key;
        final CheckBox cb;
        final TextField tf;

        RowControls(String key, CheckBox cb, TextField tf) {
            this.key = key;
            this.cb = cb;
            this.tf = tf;
        }
    }
}
