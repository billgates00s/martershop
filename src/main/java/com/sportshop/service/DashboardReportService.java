package com.sportshop.service;

import com.sportshop.dto.DashboardStatsDTO;
import com.sportshop.entity.*;
import com.sportshop.repository.*;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.BaseFont;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.lowagie.text.Font;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import jakarta.mail.internet.MimeMessage;
import jakarta.mail.util.ByteArrayDataSource;
import java.io.ByteArrayOutputStream;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
public class DashboardReportService {

    @Autowired
    private DashboardService dashboardService;

    @Autowired
    private UserRepository userRepo;

    @Autowired
    private OderRepository orderRepo;

    @Autowired
    private OderDetailRepository orderDetailRepo;

    @Autowired
    private BillRepository billRepo;

    @Autowired
    private JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String mailFrom;

    public int sendReport() throws Exception {
        DashboardStatsDTO stats = dashboardService.getStats();
        List<UserEntity> admins = userRepo.findAdmins();

        if (admins == null || admins.isEmpty())
            return 0;

        byte[] pdfBytes = generatePDF(stats);
        byte[] excelBytes = generateExcel();

        String now = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
        String dateOnly = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));

        int sentCount = 0;
        for (UserEntity admin : admins) {
            try {
                if (admin.getEmail() == null || admin.getEmail().isBlank())
                    continue;

                MimeMessage message = mailSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");

                helper.setFrom(mailFrom, "HcShop System");
                helper.setTo(admin.getEmail());
                helper.setSubject("[HcShop] Báo cáo Dashboard Doanh thu - " + dateOnly);

                String html = buildHtmlContent(stats, now);
                helper.setText(html, true);

                String dateFileSuffix = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
                helper.addAttachment("Dashboard_Report_" + dateFileSuffix + ".pdf",
                        new ByteArrayDataSource(pdfBytes, "application/pdf"));
                helper.addAttachment("Daily_Orders_Detail_" + dateFileSuffix + ".xlsx",
                        new ByteArrayDataSource(excelBytes,
                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));

                mailSender.send(message);
                sentCount++;
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        return sentCount;
    }

    private byte[] generatePDF(DashboardStatsDTO stats) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 30, 30, 30, 30);
        PdfWriter.getInstance(document, out);
        document.open();

        BaseFont baseFont;
        try {
            baseFont = BaseFont.createFont("C:\\Windows\\Fonts\\arial.ttf", BaseFont.IDENTITY_H, BaseFont.EMBEDDED);
        } catch (Exception e) {
            baseFont = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.WINANSI, BaseFont.EMBEDDED);
        }

        Font fontHeader = new Font(baseFont, 18, Font.BOLD, java.awt.Color.WHITE);
        Font fontSection = new Font(baseFont, 12, Font.BOLD, new java.awt.Color(30, 41, 59));
        Font fontSmall = new Font(baseFont, 9, Font.NORMAL, new java.awt.Color(100, 116, 139));
        Font fontStat = new Font(baseFont, 13, Font.BOLD, new java.awt.Color(30, 58, 138));
        Font fontTableHead = new Font(baseFont, 9, Font.BOLD, new java.awt.Color(71, 85, 105));
        Font fontTableRow = new Font(baseFont, 9, Font.NORMAL);

        DecimalFormat df = new DecimalFormat("#,###");

        // Header
        PdfPTable headerTable = new PdfPTable(1);
        headerTable.setWidthPercentage(100);
        PdfPCell headerCell = new PdfPCell(new Phrase("📊 HC SHOP - BÁO CÁO DASHBOARD", fontHeader));
        headerCell.setBackgroundColor(new java.awt.Color(79, 70, 229));
        headerCell.setHorizontalAlignment(Element.ALIGN_CENTER);
        headerCell.setPadding(20);
        headerCell.setBorder(0);
        headerTable.addCell(headerCell);
        document.add(headerTable);

        Paragraph timeP = new Paragraph(
                "Báo cáo tự động lúc: " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")),
                fontSmall);
        timeP.setAlignment(Element.ALIGN_CENTER);
        timeP.setSpacingBefore(5);
        timeP.setSpacingAfter(20);
        document.add(timeP);

        // 1. Overview
        addSectionTitle(document, "🏆 Thống kê tổng quan", fontSection);
        PdfPTable overTable = new PdfPTable(3);
        overTable.setWidthPercentage(100);
        overTable.setSpacingBefore(10);
        addStatCell(overTable, "TỔNG DOANH THU", df.format(stats.getOverview().getTotalRevenue()) + " đ", fontSmall,
                fontStat, new java.awt.Color(239, 246, 255));
        addStatCell(overTable, "TỔNG ĐƠN HÀNG", String.valueOf(stats.getOverview().getTotalOrders()), fontSmall,
                fontStat, new java.awt.Color(236, 253, 245));
        addStatCell(overTable, "SP ĐÃ BÁN", String.valueOf(stats.getOverview().getTotalProductsSold()), fontSmall,
                fontStat, new java.awt.Color(255, 251, 235));
        document.add(overTable);

        PdfPTable overTable2 = new PdfPTable(4);
        overTable2.setWidthPercentage(100);
        overTable2.setSpacingBefore(5);
        addStatCellSmall(overTable2, "KHÁCH HÀNG", String.valueOf(stats.getOverview().getTotalCustomers()), fontSmall,
                fontTableRow, new java.awt.Color(248, 250, 252));
        addStatCellSmall(overTable2, "AOV", df.format(stats.getOverview().getAverageOrderValue()) + " đ", fontSmall,
                fontTableRow, new java.awt.Color(248, 250, 252));
        addStatCellSmall(overTable2, "CHUYỂN ĐỔI", stats.getOverview().getConversionRate() + "%", fontSmall,
                fontTableRow, new java.awt.Color(248, 250, 252));
        addStatCellSmall(overTable2, "TRUY CẬP", String.valueOf(stats.getOverview().getTotalVisits()), fontSmall,
                fontTableRow, new java.awt.Color(248, 250, 252));
        document.add(overTable2);

        PdfPTable overTable3 = new PdfPTable(3);
        overTable3.setWidthPercentage(100);
        overTable3.setSpacingBefore(5);
        addStatCellSmall(overTable3, "TỔNG SP", String.valueOf(stats.getOverview().getTotalProducts()), fontSmall,
                fontTableRow, new java.awt.Color(248, 250, 252));
        addStatCellSmall(overTable3, "DANH MỤC", String.valueOf(stats.getOverview().getTotalCategories()), fontSmall,
                fontTableRow, new java.awt.Color(248, 250, 252));
        java.awt.Color lowBg = stats.getOverview().getLowStock() > 0 ? new java.awt.Color(255, 241, 242)
                : new java.awt.Color(248, 250, 252);
        addStatCellSmall(overTable3, "SẮP HẾT HÀNG", String.valueOf(stats.getOverview().getLowStock()), fontSmall,
                fontTableRow, lowBg);
        document.add(overTable3);

        // 2. Today
        addSectionTitle(document, "📅 Thống kê hôm nay", fontSection);
        PdfPTable todayTable = new PdfPTable(3);
        todayTable.setWidthPercentage(100);
        todayTable.setSpacingBefore(10);
        addStatCell(todayTable, "DOANH THU", df.format(stats.getToday().getRevenue()) + " đ", fontSmall, fontStat,
                new java.awt.Color(254, 242, 242));
        addStatCell(todayTable, "ĐƠN HÀNG", String.valueOf(stats.getToday().getOrders()), fontSmall, fontStat,
                new java.awt.Color(240, 249, 255));
        addStatCell(todayTable, "SP ĐÃ BÁN", String.valueOf(stats.getToday().getProductsSold()), fontSmall, fontStat,
                new java.awt.Color(236, 253, 245));
        document.add(todayTable);

        // 3. This Month
        addSectionTitle(document, "📊 Thống kê tháng này", fontSection);
        PdfPTable monthTable = new PdfPTable(3);
        monthTable.setWidthPercentage(100);
        monthTable.setSpacingBefore(10);
        addStatCell(monthTable, "DOANH THU THÁNG", df.format(stats.getThisMonth().getRevenue()) + " đ", fontSmall,
                fontStat, new java.awt.Color(255, 247, 237));
        addStatCell(monthTable, "ĐƠN HÀNG THÁNG", String.valueOf(stats.getThisMonth().getOrders()), fontSmall, fontStat,
                new java.awt.Color(245, 243, 255));
        addStatCell(monthTable, "SP ĐÃ BÁN THÁNG", String.valueOf(stats.getThisMonth().getProductsSold()), fontSmall,
                fontStat, new java.awt.Color(240, 253, 244));
        document.add(monthTable);

        if (stats.getOverview().getLowStock() > 0) {
            PdfPTable warnTable = new PdfPTable(1);
            warnTable.setWidthPercentage(100);
            warnTable.setSpacingBefore(15);
            PdfPCell warnCell = new PdfPCell(new Phrase(
                    "⚠️ Cảnh báo tồn kho: Có " + stats.getOverview().getLowStock() + " sản phẩm sắp hết hàng (< 10).",
                    fontSmall));
            warnCell.setBackgroundColor(new java.awt.Color(255, 241, 242));
            warnCell.setBorderColor(new java.awt.Color(253, 164, 185));
            warnCell.setPadding(10);
            warnTable.addCell(warnCell);
            document.add(warnTable);
        }

        // 4. Top 10
        addSectionTitle(document, "🔥 Top 10 Sản phẩm bán chạy", fontSection);
        PdfPTable topTable = new PdfPTable(new float[] { 1, 6, 3, 2 });
        topTable.setWidthPercentage(100);
        topTable.setSpacingBefore(10);
        String[] hs = { "#", "SẢN PHẨM", "DOANH THU", "ĐÃ BÁN" };
        for (String h : hs) {
            PdfPCell c = new PdfPCell(new Phrase(h, fontTableHead));
            c.setBackgroundColor(new java.awt.Color(248, 250, 252));
            c.setPadding(8);
            topTable.addCell(c);
        }
        int r = 1;
        for (DashboardStatsDTO.ProductRevenuePoint p : stats.getTop10Products()) {
            addTableCellPDF(topTable, String.valueOf(r++), fontTableRow);
            addTableCellPDF(topTable, p.getName(), fontTableRow);
            addTableCellPDF(topTable, df.format(p.getRevenue()) + " đ", fontTableRow);
            addTableCellPDF(topTable, String.valueOf(p.getSold()), fontTableRow);
        }
        document.add(topTable);

        document.close();
        return out.toByteArray();
    }

    private void addSectionTitle(Document doc, String text, Font font) throws Exception {
        Paragraph p = new Paragraph(text, font);
        p.setSpacingBefore(15);
        p.setSpacingAfter(5);
        doc.add(p);
    }

    private void addStatCell(PdfPTable table, String label, String val, Font fl, Font fv, java.awt.Color bg) {
        PdfPCell c = new PdfPCell();
        c.setBackgroundColor(bg);
        c.setPadding(12);
        c.setBorderColor(java.awt.Color.WHITE);
        c.addElement(new Phrase(label, fl));
        Paragraph p = new Paragraph(val, fv);
        p.setAlignment(Element.ALIGN_CENTER);
        c.addElement(p);
        table.addCell(c);
    }

    private void addStatCellSmall(PdfPTable table, String label, String val, Font fl, Font fv, java.awt.Color bg) {
        PdfPCell c = new PdfPCell();
        c.setBackgroundColor(bg);
        c.setPadding(8);
        c.setBorderColor(new java.awt.Color(241, 245, 249));
        c.addElement(new Phrase(label, fl));
        Paragraph p = new Paragraph(val, fv);
        p.setAlignment(Element.ALIGN_CENTER);
        c.addElement(p);
        table.addCell(c);
    }

    private void addTableCellPDF(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setPadding(6);
        cell.setBorderColor(new java.awt.Color(241, 245, 249));
        table.addCell(cell);
    }

    private byte[] generateExcel() throws Exception {
        List<OderEntity> listOrders = orderRepo.findAll(
                org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "id"));

        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("Orders Detail");

        CellStyle headerStyle = workbook.createCellStyle();
        headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        headerStyle.setBorderBottom(BorderStyle.THIN);
        headerStyle.setBorderLeft(BorderStyle.THIN);
        headerStyle.setBorderRight(BorderStyle.THIN);
        headerStyle.setBorderTop(BorderStyle.THIN);
        headerStyle.setAlignment(HorizontalAlignment.CENTER);

        org.apache.poi.ss.usermodel.Font headerFont = workbook.createFont();
        headerFont.setBold(true);
        headerStyle.setFont(headerFont);

        Row headerRow = sheet.createRow(0);
        String[] headers = { "Mã Đơn", "Khách hàng", "SĐT", "Địa chỉ", "Sản phẩm", "Số lượng", "Đơn giá", "Thành tiền",
                "Giảm giá", "Thực nhận", "Ngày đặt" };
        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }

        CellStyle currencyStyle = workbook.createCellStyle();
        currencyStyle.setDataFormat(workbook.createDataFormat().getFormat("#,##0"));
        currencyStyle.setBorderBottom(BorderStyle.THIN);
        currencyStyle.setBorderLeft(BorderStyle.THIN);
        currencyStyle.setBorderRight(BorderStyle.THIN);
        currencyStyle.setBorderTop(BorderStyle.THIN);

        CellStyle normalBorder = workbook.createCellStyle();
        normalBorder.setBorderBottom(BorderStyle.THIN);
        normalBorder.setBorderLeft(BorderStyle.THIN);
        normalBorder.setBorderRight(BorderStyle.THIN);
        normalBorder.setBorderTop(BorderStyle.THIN);

        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm");
        int rowIdx = 1;

        for (OderEntity order : listOrders) {
            List<OderDetailEntity> details = orderDetailRepo.findByOrderId(order.getId());
            List<BillEntity> bills = billRepo.findByOrderbill_Id(order.getId());
            long disc = !bills.isEmpty() && bills.get(0).getDiscount() != null ? bills.get(0).getDiscount() : 0;
            long totalRec = !bills.isEmpty() && bills.get(0).getTotalMoneyaftersaleoff() != null
                    ? bills.get(0).getTotalMoneyaftersaleoff()
                    : 0;

            for (OderDetailEntity d : details) {
                Row row = sheet.createRow(rowIdx++);
                Cell c0 = row.createCell(0);
                c0.setCellValue(order.getId());
                c0.setCellStyle(normalBorder);
                Cell c1 = row.createCell(1);
                c1.setCellValue(order.getCustomerName());
                c1.setCellStyle(normalBorder);
                Cell c2 = row.createCell(2);
                c2.setCellValue(order.getPhone());
                c2.setCellStyle(normalBorder);
                Cell c3 = row.createCell(3);
                c3.setCellValue(order.getAddressO());
                c3.setCellStyle(normalBorder);
                Cell c4 = row.createCell(4);
                c4.setCellValue(d.getProduct() != null ? d.getProduct().getName() : "Sản phẩm đã bị xoá");
                c4.setCellStyle(normalBorder);
                Cell c5 = row.createCell(5);
                c5.setCellValue(d.getAmount());
                c5.setCellStyle(normalBorder);

                Cell c6 = row.createCell(6);
                c6.setCellValue(d.getPrice());
                c6.setCellStyle(currencyStyle);
                Cell c7 = row.createCell(7);
                c7.setCellValue(d.getAmount() * d.getPrice());
                c7.setCellStyle(currencyStyle);
                Cell c8 = row.createCell(8);
                c8.setCellValue(disc);
                c8.setCellStyle(currencyStyle);
                Cell c9 = row.createCell(9);
                c9.setCellValue(totalRec);
                c9.setCellStyle(currencyStyle);

                Cell c10 = row.createCell(10);
                c10.setCellValue(order.getCreatedDate() != null ? sdf.format(order.getCreatedDate()) : "");
                c10.setCellStyle(normalBorder);
            }
        }

        for (int i = 0; i < headers.length; i++)
            sheet.autoSizeColumn(i);

        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        workbook.write(bos);
        workbook.close();
        return bos.toByteArray();
    }

    private String buildHtmlContent(DashboardStatsDTO stats, String now) {
        DecimalFormat df = new DecimalFormat("#,###");

        String stockWarningHtml = "";
        if (stats.getOverview().getLowStock() > 0) {
            stockWarningHtml = "    <div style='background-color: #fff1f2; padding: 15px; border-radius: 8px; border: 1px solid #fda4af; margin-bottom: 25px;'>"
                    +
                    "      <p style='margin: 0; color: #9f1239; font-size: 14px;'>⚠️ <b>Cảnh báo tồn kho:</b> Có <b>"
                    + stats.getOverview().getLowStock()
                    + "</b> sản phẩm sắp hết hàng (số lượng <= 10). Vui lòng kiểm tra và nhập thêm hàng.</p>" +
                    "    </div>";
        }

        StringBuilder top10Html = new StringBuilder();
        int rank = 1;
        for (DashboardStatsDTO.ProductRevenuePoint p : stats.getTop10Products()) {
            top10Html.append("<tr style='border-bottom: 1px solid #f1f5f9;'>")
                    .append("<td style='padding: 12px; font-size: 12px; color: #64748b;'>").append(rank++)
                    .append("</td>")
                    .append("<td style='padding: 12px; font-size: 12px; color: #334155;'>").append(p.getName())
                    .append("</td>")
                    .append("<td style='padding: 12px; text-align: right; font-size: 12px; color: #4338ca; font-weight: bold;'>")
                    .append(df.format(p.getRevenue())).append(" đ</td>")
                    .append("<td style='padding: 12px; text-align: center; font-size: 12px; color: #059669;'>")
                    .append(p.getSold()).append("</td>")
                    .append("</tr>");
        }

        return "<!DOCTYPE html><html><head><meta charset='UTF-8'></head><body style='background-color: #f4f7f9; padding: 20px; font-family: Arial, sans-serif;'>"
                +
                "<div style='max-width: 700px; margin: 0 auto; background-color: #ffffff; border-radius: 10px; overflow: hidden; box-shadow: 0 4px 10px rgba(0,0,0,0.1);'>"
                +
                "  <div style='background: linear-gradient(135deg, #5c4eb4 0%, #7e69d3 100%); padding: 30px; text-align: center; color: #ffffff;'>"
                +
                "    <h2 style='margin: 0; font-size: 26px;'>📊 HC SHOP - BÁO CÁO DASHBOARD</h2>" +
                "    <p style='margin: 5px 0 0 0; opacity: 0.9; font-size: 14px;'>Báo cáo tự động từ hệ thống • " + now
                + "</p>" +
                "  </div>" +
                "  <div style='padding: 25px;'>" +
                "    <h3 style='margin-top: 0; color: #334155; border-left: 4px solid #5c4eb4; padding-left: 10px; font-size: 17px;'>🏆 Thống kê tổng quan</h3>"
                +
                "    <table style='width: 100%; border-collapse: separate; border-spacing: 10px; margin-bottom: 20px;'>"
                +
                "      <tr>" +
                "        <td style='background-color: #eff6ff; padding: 20px; border-radius: 8px; width: 33.3%; text-align: center; border: 1px solid #dbeafe;'>"
                +
                "          <div style='font-size: 11px; color: #3b82f6; font-weight: bold;'>TỔNG DOANH THU</div>" +
                "          <div style='font-size: 18px; font-weight: 800; color: #1e40af; margin-top: 5px;'>"
                + df.format(stats.getOverview().getTotalRevenue()) + " đ</div>" +
                "        </td>" +
                "        <td style='background-color: #ecfdf5; padding: 20px; border-radius: 8px; width: 33.3%; text-align: center; border: 1px solid #d1fae5;'>"
                +
                "          <div style='font-size: 11px; color: #10b981; font-weight: bold;'>TỔNG ĐƠN HÀNG</div>" +
                "          <div style='font-size: 18px; font-weight: 800; color: #065f46; margin-top: 5px;'>"
                + stats.getOverview().getTotalOrders() + "</div>" +
                "        </td>" +
                "        <td style='background-color: #fffbeb; padding: 20px; border-radius: 8px; width: 33.3%; text-align: center; border: 1px solid #fef3c7;'>"
                +
                "          <div style='font-size: 11px; color: #f59e0b; font-weight: bold;'>SP ĐÃ BÁN</div>" +
                "          <div style='font-size: 18px; font-weight: 800; color: #92400e; margin-top: 5px;'>"
                + stats.getOverview().getTotalProductsSold() + "</div>" +
                "        </td>" +
                "      </tr>" +
                "    </table>" +
                "    <table style='width: 100%; border-collapse: separate; border-spacing: 5px; margin-bottom: 30px;'>"
                +
                "      <tr>" +
                "        <td style='background: #f8fafc; padding: 12px; border-radius: 6px; text-align: center; width: 25%; border: 1px solid #f1f5f9;'>"
                +
                "          <div style='font-size: 10px; color: #64748b;'>KHÁCH HÀNG</div>" +
                "          <div style='font-size: 13px; font-weight: 700; color: #334155;'>"
                + stats.getOverview().getTotalCustomers() + "</div>" +
                "        </td>" +
                "        <td style='background: #f8fafc; padding: 12px; border-radius: 6px; text-align: center; width: 25%; border: 1px solid #f1f5f9;'>"
                +
                "          <div style='font-size: 10px; color: #64748b;'>AOV</div>" +
                "          <div style='font-size: 13px; font-weight: 700; color: #334155;'>"
                + df.format(stats.getOverview().getAverageOrderValue()) + " đ</div>" +
                "        </td>" +
                "        <td style='background: #f8fafc; padding: 12px; border-radius: 6px; text-align: center; width: 25%; border: 1px solid #f1f5f9;'>"
                +
                "          <div style='font-size: 10px; color: #64748b;'>CHUYỂN ĐỔI</div>" +
                "          <div style='font-size: 13px; font-weight: 700; color: #334155;'>"
                + stats.getOverview().getConversionRate() + "%</div>" +
                "        </td>" +
                "        <td style='background: #f8fafc; padding: 12px; border-radius: 6px; text-align: center; width: 25%; border: 1px solid #f1f5f9;'>"
                +
                "          <div style='font-size: 10px; color: #64748b;'>TRUY CẬP</div>" +
                "          <div style='font-size: 13px; font-weight: 700; color: #334155;'>"
                + stats.getOverview().getTotalVisits() + "</div>" +
                "        </td>" +
                "      </tr>" +
                "    </table>" +
                "    <table style='width: 100%; border-collapse: separate; border-spacing: 5px; margin-bottom: 30px;'>"
                +
                "      <tr>" +
                "        <td style='background: #f8fafc; padding: 12px; border-radius: 6px; text-align: center; width: 33.3%; border: 1px solid #f1f5f9;'>"
                +
                "          <div style='font-size: 10px; color: #64748b;'>TỔNG SP</div>" +
                "          <div style='font-size: 13px; font-weight: 700; color: #334155;'>"
                + stats.getOverview().getTotalProducts() + "</div>" +
                "        </td>" +
                "        <td style='background: #f8fafc; padding: 12px; border-radius: 6px; text-align: center; width: 33.3%; border: 1px solid #f1f5f9;'>"
                +
                "          <div style='font-size: 10px; color: #64748b;'>DANH MỤC</div>" +
                "          <div style='font-size: 13px; font-weight: 700; color: #334155;'>"
                + stats.getOverview().getTotalCategories() + "</div>" +
                "        </td>" +
                "        <td style='background: " + (stats.getOverview().getLowStock() > 0 ? "#fff1f2" : "#f8fafc")
                + "; padding: 12px; border-radius: 6px; text-align: center; width: 33.3%; border: 1px solid "
                + (stats.getOverview().getLowStock() > 0 ? "#fda4af" : "#f1f5f9") + ";'>" +
                "          <div style='font-size: 10px; color: "
                + (stats.getOverview().getLowStock() > 0 ? "#be123c" : "#64748b") + ";'>SẮP HẾT HÀNG</div>" +
                "          <div style='font-size: 13px; font-weight: 700; color: "
                + (stats.getOverview().getLowStock() > 0 ? "#be123c" : "#334155") + ";'>"
                + stats.getOverview().getLowStock() + "</div>" +
                "        </td>" +
                "      </tr>" +
                "    </table>" +
                "    <h3 style='color: #475569; border-left: 4px solid #ef4444; padding-left: 10px; font-size: 17px;'>📅 Thống kê hôm nay</h3>"
                +
                "    <table style='width: 100%; border-collapse: separate; border-spacing: 12px; margin-bottom: 30px;'>"
                +
                "      <tr>" +
                "        <td style='background-color: #fef2f2; padding: 20px; border-radius: 8px; border: 1px solid #fee2e2; text-align: center;'>"
                +
                "          <div style='font-size: 11px; color: #be123c;'>DOANH THU</div>" +
                "          <div style='font-size: 18px; font-weight: 800; color: #9f1239; margin-top: 5px;'>"
                + df.format(stats.getToday().getRevenue()) + " đ</div>" +
                "          <div style='font-size: 11px; margin-top: 3px; color: "
                + (stats.getToday().getRevenueChange() >= 0 ? "#10b981" : "#ef4444") + ";'>"
                + (stats.getToday().getRevenueChange() >= 0 ? "▲" : "▼") + " "
                + Math.abs(stats.getToday().getRevenueChange()) + "%</div>" +
                "        </td>" +
                "        <td style='background-color: #f0f9ff; padding: 20px; border-radius: 8px; border: 1px solid #e0f2fe; text-align: center;'>"
                +
                "          <div style='font-size: 11px; color: #0369a1;'>ĐƠN HÀNG</div>" +
                "          <div style='font-size: 18px; font-weight: 800; color: #075985; margin-top: 5px;'>"
                + stats.getToday().getOrders() + "</div>" +
                "          <div style='font-size: 11px; margin-top: 3px; color: "
                + (stats.getToday().getOrdersChange() >= 0 ? "#10b981" : "#ef4444") + ";'>"
                + (stats.getToday().getOrdersChange() >= 0 ? "▲" : "▼") + " "
                + Math.abs(stats.getToday().getOrdersChange()) + "%</div>" +
                "        </td>" +
                "        <td style='background-color: #ecfdf5; padding: 20px; border-radius: 8px; border: 1px solid #d1fae5; text-align: center;'>"
                +
                "          <div style='font-size: 11px; color: #047857;'>SẢN PHẨM</div>" +
                "          <div style='font-size: 18px; font-weight: 800; color: #064e3b; margin-top: 5px;'>"
                + stats.getToday().getProductsSold() + "</div>" +
                "          <div style='font-size: 11px; margin-top: 3px; color: "
                + (stats.getToday().getProductsSoldChange() >= 0 ? "#10b981" : "#ef4444") + ";'>"
                + (stats.getToday().getProductsSoldChange() >= 0 ? "▲" : "▼") + " "
                + Math.abs(stats.getToday().getProductsSoldChange()) + "%</div>" +
                "        </td>" +
                "      </tr>" +
                "    </table>" +
                "    <h3 style='color: #475569; border-left: 4px solid #f59e0b; padding-left: 10px; font-size: 17px;'>📊 Thống kê tháng này</h3>"
                +
                "    <table style='width: 100%; border-collapse: separate; border-spacing: 12px; margin-bottom: 30px;'>"
                +
                "      <tr>" +
                "        <td style='background-color: #fff7ed; padding: 20px; border-radius: 8px; border: 1px solid #ffedd5; text-align: center;'>"
                +
                "          <div style='font-size: 11px; color: #c2410c;'>DOANH THU THÁNG</div>" +
                "          <div style='font-size: 18px; font-weight: 800; color: #9a3412; margin-top: 5px;'>"
                + df.format(stats.getThisMonth().getRevenue()) + " đ</div>" +
                "        </td>" +
                "        <td style='background-color: #f5f3ff; padding: 20px; border-radius: 8px; border: 1px solid #ede9fe; text-align: center;'>"
                +
                "          <div style='font-size: 11px; color: #6d28d9;'>ĐƠN HÀNG THÁNG</div>" +
                "          <div style='font-size: 18px; font-weight: 800; color: #4c1d95; margin-top: 5px;'>"
                + stats.getThisMonth().getOrders() + "</div>" +
                "        </td>" +
                "        <td style='background-color: #f0fdf4; padding: 20px; border-radius: 8px; border: 1px solid #dcfce7; text-align: center;'>"
                +
                "          <div style='font-size: 11px; color: #15803d;'>SP ĐÃ BÁN THÁNG</div>" +
                "          <div style='font-size: 18px; font-weight: 800; color: #14532d; margin-top: 5px;'>"
                + stats.getThisMonth().getProductsSold() + "</div>" +
                "        </td>" +
                "      </tr>" +
                "    </table>" +
                stockWarningHtml +
                "    <h3 style='color: #475569; border-left: 4px solid #f97316; padding-left: 10px; font-size: 17px; margin-top: 40px;'>🔥 Top 10 sản phẩm bán chạy</h3>"
                +
                "    <table style='width: 100%; border-collapse: collapse; margin-top: 15px; border: 1px solid #e2e8f0;'>"
                +
                "      <thead><tr style='background-color: #f8fafc;'>" +
                "        <th style='padding: 12px; text-align: left; font-size: 12px; color: #64748b; border-bottom: 2px solid #e2e8f0;'>#</th>"
                +
                "        <th style='padding: 12px; text-align: left; font-size: 12px; color: #64748b; border-bottom: 2px solid #e2e8f0;'>Sản phẩm</th>"
                +
                "        <th style='padding: 12px; text-align: right; font-size: 12px; color: #64748b; border-bottom: 2px solid #e2e8f0;'>Doanh thu</th>"
                +
                "        <th style='padding: 12px; text-align: center; font-size: 12px; color: #64748b; border-bottom: 2px solid #e2e8f0;'>Đã bán</th>"
                +
                "      </tr></thead><tbody>" +
                top10Html.toString() +
                "    </tbody></table>" +
                "    <div style='text-align: center; margin-top: 50px; border-top: 1px solid #f1f5f9; padding-top: 30px;'>"
                +
                "      <p style='font-size: 12px; color: #94a3b8;'>Báo cáo tự động từ <b>HcShop Admin System</b><br>Đính kèm file PDF báo cáo Dashboard và Excel chi tiết đơn hàng.<br>© 2026 HcShop. All rights reserved.</p>"
                +
                "    </div>" +
                "  </div>" +
                "</div></body></html>";
    }
}
