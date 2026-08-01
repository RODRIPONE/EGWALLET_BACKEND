package com.egwallet.server.export.service;

import com.egwallet.server.common.enums.TransactionType;
import com.egwallet.server.common.exception.PremiumRequiredException;
import com.egwallet.server.subscription.service.SubscriptionService;
import com.egwallet.server.transaction.entity.Transaction;
import com.egwallet.server.transaction.repository.TransactionRepository;
import com.itextpdf.io.font.constants.StandardFonts;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.borders.Border;
import com.itextpdf.layout.borders.SolidBorder;
import com.itextpdf.layout.element.*;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class ExportService {

    private final TransactionRepository transactionRepository;
    private final SubscriptionService subscriptionService;

    private static final DeviceRgb GOLD  = new DeviceRgb(212, 175, 55);
    private static final DeviceRgb NAVY  = new DeviceRgb(15, 23, 42);
    private static final DeviceRgb GREEN = new DeviceRgb(22, 163, 74);
    private static final DeviceRgb RED   = new DeviceRgb(220, 38, 38);
    private static final DeviceRgb LIGHT = new DeviceRgb(248, 250, 252);

    // ── EXPORT CSV ────────────────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public byte[] exportCsv(Long userId, LocalDate startDate, LocalDate endDate, Long accountId) {
        List<Transaction> transactions = fetchTransactions(userId, startDate, endDate, accountId);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PrintWriter writer = new PrintWriter(out);
        writer.print('\uFEFF'); // BOM UTF-8 pour Excel
        writer.println("Date,Type,Compte,Catégorie,Montant (FCFA),Description,Notes");

        transactions.forEach(tx -> {
            String sign   = TransactionType.EXPENSE.equals(tx.getType()) ? "-" : "+";
            String amount = sign + tx.getAmount().toPlainString();
            writer.printf("%s,%s,%s,%s,%s,%s,%s%n",
                    tx.getDate(),
                    tx.getType().name(),
                    escapeCSV(tx.getAccount().getName()),
                    tx.getCategory() != null ? escapeCSV(tx.getCategory().getName()) : "Transfert",
                    amount,
                    escapeCSV(tx.getDescription()),
                    tx.getNotes() != null ? escapeCSV(tx.getNotes()) : "");
        });

        writer.flush();
        log.info("Export CSV : userId={}, {} transactions", userId, transactions.size());
        return out.toByteArray();
    }

    // ── EXPORT PDF (PREMIUM) ──────────────────────────────────────────────────
    @Transactional(readOnly = true)
    public byte[] exportPdf(Long userId, int year, Integer month) {
        if (!subscriptionService.isPremium(userId)) {
            throw new PremiumRequiredException("L'export PDF est réservé aux abonnés Premium.");
        }

        LocalDate startDate = month != null
                ? LocalDate.of(year, month, 1)
                : LocalDate.of(year, 1, 1);
        LocalDate endDate = month != null
                ? startDate.withDayOfMonth(startDate.lengthOfMonth())
                : LocalDate.of(year, 12, 31);

        List<Transaction> transactions = fetchTransactions(userId, startDate, endDate, null);

        BigDecimal totalIncome  = sum(transactions, TransactionType.INCOME);
        BigDecimal totalExpense = sum(transactions, TransactionType.EXPENSE);
        BigDecimal netBalance   = totalIncome.subtract(totalExpense);

        // CORRECTION : un seul ByteArrayOutputStream partagé avec PdfWriter
        ByteArrayOutputStream baos = new ByteArrayOutputStream();

        try {
            PdfWriter   pdfWriter = new PdfWriter(baos);
            PdfDocument pdfDoc    = new PdfDocument(pdfWriter);
            Document    document  = new Document(pdfDoc, PageSize.A4);
            document.setMargins(36, 36, 36, 36);

            var boldFont   = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);
            var normalFont = PdfFontFactory.createFont(StandardFonts.HELVETICA);

            // ── En-tête ───────────────────────────────────────────────────────
            Table header = new Table(UnitValue.createPercentArray(new float[]{60, 40}))
                    .setWidth(UnitValue.createPercentValue(100));

            header.addCell(new Cell()
                    .add(new Paragraph("EGWallet")
                            .setFont(boldFont).setFontSize(22).setFontColor(GOLD))
                    .setBorder(Border.NO_BORDER)
                    .setBackgroundColor(NAVY).setPadding(12));

            header.addCell(new Cell()
                    .add(new Paragraph("Rapport Financier\n" + buildPeriodLabel(year, month))
                            .setFont(normalFont).setFontSize(10)
                            .setFontColor(ColorConstants.WHITE)
                            .setTextAlignment(TextAlignment.RIGHT))
                    .setBorder(Border.NO_BORDER)
                    .setBackgroundColor(NAVY).setPadding(12));

            document.add(header);
            document.add(new Paragraph("\n"));

            // ── Résumé ────────────────────────────────────────────────────────
            document.add(new Paragraph("Résumé")
                    .setFont(boldFont).setFontSize(13).setFontColor(NAVY));

            Table summaryTable = new Table(
                    UnitValue.createPercentArray(new float[]{33, 33, 34}))
                    .setWidth(UnitValue.createPercentValue(100));

            addSummaryCell(summaryTable, boldFont, normalFont, "REVENUS",   totalIncome,  GREEN);
            addSummaryCell(summaryTable, boldFont, normalFont, "DÉPENSES",  totalExpense, RED);
            addSummaryCell(summaryTable, boldFont, normalFont, "BILAN NET", netBalance,
                    netBalance.compareTo(BigDecimal.ZERO) >= 0 ? GREEN : RED);
            document.add(summaryTable);
            document.add(new Paragraph("\n"));

            // ── Tableau des transactions ──────────────────────────────────────
            document.add(new Paragraph("Transactions")
                    .setFont(boldFont).setFontSize(13).setFontColor(NAVY));

            if (transactions.isEmpty()) {
                document.add(new Paragraph("Aucune transaction sur cette période.")
                        .setFont(normalFont).setFontColor(ColorConstants.GRAY));
            } else {
                Table table = new Table(
                        UnitValue.createPercentArray(new float[]{12, 10, 28, 18, 16, 16}))
                        .setWidth(UnitValue.createPercentValue(100))
                        .setFontSize(8);

                for (String h : new String[]{"Date", "Type", "Description", "Compte", "Catégorie", "Montant"}) {
                    table.addHeaderCell(new Cell()
                            .add(new Paragraph(h).setFont(boldFont).setFontColor(ColorConstants.WHITE))
                            .setBackgroundColor(NAVY).setPadding(5)
                            .setTextAlignment(TextAlignment.CENTER));
                }

                DateTimeFormatter dtf = DateTimeFormatter.ofPattern("dd/MM/yyyy");
                boolean alt = false;
                for (Transaction tx : transactions) {
                    if (TransactionType.TRANSFER.equals(tx.getType())) continue;
                    DeviceRgb bg      = alt ? LIGHT : new DeviceRgb(255, 255, 255);
                    alt               = !alt;
                    boolean isIncome  = TransactionType.INCOME.equals(tx.getType());
                    String  amtStr    = (isIncome ? "+" : "-") + fmt(tx.getAmount());
                    DeviceRgb amtColor = isIncome ? GREEN : RED;

                    addCell(table, tx.getDate().format(dtf),      normalFont, bg, TextAlignment.CENTER);
                    addCell(table, tx.getType().name(),            normalFont, bg, TextAlignment.CENTER);
                    addCell(table, trunc(tx.getDescription(), 40), normalFont, bg, TextAlignment.LEFT);
                    addCell(table, tx.getAccount().getName(),      normalFont, bg, TextAlignment.LEFT);
                    addCell(table, tx.getCategory() != null
                            ? tx.getCategory().getName() : "-",   normalFont, bg, TextAlignment.LEFT);
                    table.addCell(new Cell()
                            .add(new Paragraph(amtStr).setFont(boldFont).setFontColor(amtColor))
                            .setBackgroundColor(bg).setPadding(4)
                            .setTextAlignment(TextAlignment.RIGHT));
                }
                document.add(table);
            }

            // ── Pied de page ──────────────────────────────────────────────────
            document.add(new Paragraph("\n\n"));
            document.add(new Paragraph(
                    "Document généré par EGWallet — " +
                    LocalDate.now().format(DateTimeFormatter.ofPattern("dd MMMM yyyy", Locale.FRENCH)))
                    .setFont(normalFont).setFontSize(8)
                    .setFontColor(ColorConstants.GRAY)
                    .setTextAlignment(TextAlignment.CENTER));

            // CORRECTION CLÉE : document.close() flush tout dans baos
            document.close();

        } catch (IOException e) {
            log.error("Erreur génération PDF : {}", e.getMessage(), e);
            throw new RuntimeException("Erreur génération PDF : " + e.getMessage());
        }

        log.info("Export PDF : userId={}, {} transactions", userId, transactions.size());
        return baos.toByteArray(); // Retourne les bytes APRÈS la fermeture
    }

    // ── UTILITAIRES ───────────────────────────────────────────────────────────

    private List<Transaction> fetchTransactions(Long userId, LocalDate from, LocalDate to, Long accountId) {
        var pageable = PageRequest.of(0, Integer.MAX_VALUE, Sort.by(Sort.Direction.ASC, "date"));
        return transactionRepository.findAllFiltered(
                userId, null, accountId, null, from, to, null, pageable).getContent();
    }

    private BigDecimal sum(List<Transaction> txs, TransactionType type) {
        return txs.stream()
                .filter(t -> type.equals(t.getType()))
                .map(Transaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private void addSummaryCell(Table table, Object boldFont, Object normalFont,
                                 String label, BigDecimal value, DeviceRgb color) {
        try {
            var bf = (com.itextpdf.kernel.font.PdfFont) boldFont;
            var nf = (com.itextpdf.kernel.font.PdfFont) normalFont;
            table.addCell(new Cell()
                    .add(new Paragraph(label).setFont(nf).setFontSize(9).setFontColor(ColorConstants.GRAY))
                    .add(new Paragraph(fmt(value)).setFont(bf).setFontSize(12).setFontColor(color))
                    .setBackgroundColor(LIGHT).setPadding(10)
                    .setBorder(new SolidBorder(ColorConstants.LIGHT_GRAY, 0.5f)));
        } catch (Exception ignored) {}
    }

    private void addCell(Table table, String text, Object font, DeviceRgb bg, TextAlignment align) {
        try {
            var f = (com.itextpdf.kernel.font.PdfFont) font;
            table.addCell(new Cell()
                    .add(new Paragraph(text).setFont(f))
                    .setBackgroundColor(bg).setPadding(4).setTextAlignment(align));
        } catch (Exception ignored) {}
    }

    private String fmt(BigDecimal amount) {
        if (amount == null) return "0 FCFA";
        return String.format("%,.0f FCFA", amount.doubleValue()).replace(",", " ");
    }

    private String buildPeriodLabel(int year, Integer month) {
        if (month != null) {
            LocalDate d = LocalDate.of(year, month, 1);
            String m = d.format(DateTimeFormatter.ofPattern("MMMM", Locale.FRENCH));
            return m.substring(0, 1).toUpperCase() + m.substring(1) + " " + year;
        }
        return "Année " + year;
    }

    private String trunc(String text, int max) {
        if (text == null) return "";
        return text.length() > max ? text.substring(0, max - 1) + "…" : text;
    }

    private String escapeCSV(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }
}
