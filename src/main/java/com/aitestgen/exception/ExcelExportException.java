package com.aitestgen.exception;

/**
 * Thrown when generating the Apache POI Excel workbook fails.
 */
public class ExcelExportException extends RuntimeException {

    public ExcelExportException(String message, Throwable cause) {
        super(message, cause);
    }
}
