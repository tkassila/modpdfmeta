package com.metait.modpdfmeta.model;

import java.nio.file.Path;

/**
 * Tiedostolistassa esitettävä tiedostoalkio.
 */
public class FileItem {
    private Path path;
    private volatile boolean dirty;
    private volatile boolean hasCharsetError;
    private volatile boolean charsetResolved;
    private volatile Path calibreOpfPath;
    private volatile boolean hasCalibreDiff;
    private volatile boolean calibreResolved;
    private volatile boolean calibreTransferPending;

    public FileItem(Path path) {
        this.path = path;
        this.dirty = false;
        this.hasCharsetError = false;
        this.charsetResolved = false;
        this.calibreOpfPath = null;
        this.hasCalibreDiff = false;
        this.calibreResolved = false;
        this.calibreTransferPending = false;
    }

    public Path getPath() {
        return path;
    }

    public void setPath(Path path) {
        this.path = path;
    }

    public String getFileName() {
        return path.getFileName().toString();
    }

    public boolean isPdf() {
        String name = getFileName().toLowerCase();
        return name.endsWith(".pdf");
    }

    public boolean isEpub() {
        String name = getFileName().toLowerCase();
        return name.endsWith(".epub");
    }

    public boolean isDirty() {
        return dirty;
    }

    public void setDirty(boolean dirty) {
        this.dirty = dirty;
    }

    public boolean hasCharsetError() {
        return hasCharsetError;
    }

    public void setHasCharsetError(boolean hasCharsetError) {
        this.hasCharsetError = hasCharsetError;
    }

    public boolean isCharsetResolved() {
        return charsetResolved;
    }

    public void markCharsetResolved() {
        this.charsetResolved = true;
        this.hasCharsetError = false;
    }

    public Path getCalibreOpfPath() {
        return calibreOpfPath;
    }

    public void setCalibreOpfPath(Path calibreOpfPath) {
        this.calibreOpfPath = calibreOpfPath;
    }

    public boolean hasCalibreMetadata() {
        return calibreOpfPath != null;
    }

    public boolean hasCalibreDiff() {
        return hasCalibreDiff;
    }

    public void setHasCalibreDiff(boolean hasCalibreDiff) {
        this.hasCalibreDiff = hasCalibreDiff;
    }

    public boolean isCalibreResolved() {
        return calibreResolved;
    }

    public boolean isCalibreTransferPending() {
        return calibreTransferPending;
    }

    public void setCalibreTransferPending(boolean calibreTransferPending) {
        this.calibreTransferPending = calibreTransferPending;
    }

    public void markCalibreResolved() {
        this.calibreResolved = true;
        this.hasCalibreDiff = false;
        this.calibreTransferPending = false;
    }

    @Override
    public String toString() {
        String prefix = dirty ? "* " : "";
        String type = isPdf() ? "[PDF] " : (isEpub() ? "[EPUB] " : "[MUU] ");
        return prefix + type + getFileName();
    }
}
