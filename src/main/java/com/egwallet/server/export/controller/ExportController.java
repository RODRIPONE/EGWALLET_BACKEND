package com.egwallet.server.export.controller;

import com.egwallet.server.export.service.ExportService;
import com.egwallet.server.user.service.UserService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@RestController
@RequestMapping("/api/v1/export")
@RequiredArgsConstructor
public class ExportController {

    private final ExportService exportService;
    private final UserService userService;

    // POST /export/csv
    @PostMapping("/csv")
    public ResponseEntity<byte[]> exportCsv(
            @AuthenticationPrincipal UserDetails ud,
            @RequestBody CsvExportRequest request) {
        Long userId = getUserId(ud);
        byte[] csv = exportService.exportCsv(
                userId, request.getStartDate(), request.getEndDate(), request.getAccountId());

        String filename = "egwallet_export_" +
                LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy-MM")) + ".csv";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }

    // POST /export/pdf
    @PostMapping("/pdf")
    public ResponseEntity<byte[]> exportPdf(
            @AuthenticationPrincipal UserDetails ud,
            @RequestBody PdfExportRequest request) {
        Long userId = getUserId(ud);
        byte[] pdf = exportService.exportPdf(userId, request.getYear(), request.getMonth());

        String filename = "egwallet_rapport_" + request.getYear() +
                (request.getMonth() != null ? "_" + String.format("%02d", request.getMonth()) : "") + ".pdf";

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }

    private Long getUserId(UserDetails ud) {
        return userService.findUserByEmail(ud.getUsername()).getId();
    }

    @Data
    public static class CsvExportRequest {
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate startDate;
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        private LocalDate endDate;
        private Long accountId;
    }

    @Data
    public static class PdfExportRequest {
        private String type;
        private int year;
        private Integer month;
    }
}
