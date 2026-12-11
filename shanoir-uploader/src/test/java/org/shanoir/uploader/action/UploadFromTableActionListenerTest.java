/**
 * Shanoir NG - Import, manage and share neuroimaging data
 * Copyright (C) 2009-2019 Inria - https://www.inria.fr/
 * Contact us on https://project.inria.fr/shanoir/
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program. If not, see https://www.gnu.org/licenses/gpl-3.0.html
 */

package org.shanoir.uploader.action;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.lang.reflect.Method;
import java.time.LocalDateTime;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

class UploadFromTableActionListenerTest {

    private static String handleCell(Cell cell, boolean specialHandling) throws Exception {
        Method method = UploadFromTableActionListener.class.getDeclaredMethod("handleCell", Cell.class, boolean.class);
        method.setAccessible(true);
        return (String) method.invoke(new UploadFromTableActionListener(null, null), cell, specialHandling);
    }

    private static Cell dateCell(XSSFWorkbook workbook, LocalDateTime value) {
        CellStyle dateStyle = workbook.createCellStyle();
        dateStyle.setDataFormat(workbook.getCreationHelper().createDataFormat().getFormat("dd/mm/yyyy"));
        Cell cell = workbook.createSheet().createRow(0).createCell(0);
        cell.setCellValue(value);
        cell.setCellStyle(dateStyle);
        return cell;
    }

    @Test
    void dateFormattedStudyDateCellIsConvertedToDicomDate() throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            // A time of day other than midnight: a minutes pattern instead of the month one would show up
            Cell cell = dateCell(workbook, LocalDateTime.of(2022, 7, 8, 14, 35));
            assertEquals("20220708", handleCell(cell, false));
        }
    }

    @Test
    void dateFormattedBirthDateCellIsConverted() throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Cell cell = dateCell(workbook, LocalDateTime.of(1980, 1, 31, 0, 0));
            assertEquals("31/01/1980", handleCell(cell, true));
        }
    }

    @Test
    void textStudyDateRangeIsKeptAsIs() throws Exception {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Cell cell = workbook.createSheet().createRow(0).createCell(0);
            cell.setCellValue(" 20220701-20220708 ");
            assertEquals("20220701-20220708", handleCell(cell, false));
        }
    }
}
