package com.sportshop.controller;

import com.sportshop.entity.*;
import com.sportshop.repository.*;
import com.sportshop.response.PageResponse;
import com.sportshop.service.ProductStockService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.beans.factory.annotation.Value;

import java.io.IOException;
import java.util.Date;
import java.util.List;
import java.util.Map;

import jakarta.servlet.http.HttpServletResponse;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import jakarta.mail.internet.MimeMessage;
import java.text.SimpleDateFormat;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;

@CrossOrigin
@RestController
@RequestMapping("/order")
public class OrderController {

    @Autowired
    private OderRepository orderRepo;

    @Autowired
    private UserRepository userRepo;

    @Autowired
    private BillRepository billRepo;

    @Autowired
    private MethodOfPaymentRepository mopRepo;

    @Autowired
    private ShipMethodRepository smRepo;

    @Autowired
    private CartDetailRepository cartDetailRepo;

    @Autowired
    private BillStatusRepository billStatusRepo;

    @Autowired
    private OderDetailRepository orderDetailRepo;

    @Autowired
    private CartStatusRepository cartStatusRepo;

    @Autowired
    private ShopcartRepository shopcartRepo;

    @Autowired
    private ColorRepository colorRepo;

    @Autowired
    private MaterialRepository materialRepo;

    @Autowired
    private DimensionsRepository dimensionsRepo;

    @Autowired
    private ProductRepository productRepo;

    @Autowired
    private VoucherRepository voucherRepo;

    @Autowired
    private ProductStockService productStockService;

    @Autowired
    private OrderDeleteHistoryRepository deleteHistoryRepo;

    @Autowired
    private JavaMailSender mailSender;

    @Value("${spring.mail.username}")
    private String mailFrom;

    @GetMapping("/mop")
    public List<MethodOfPaymentEnity> getMop() {
        return mopRepo.findAll();
    }

    @GetMapping("/products")
    public List<ProductEntity> getProducts() {
        return productRepo.findAll();
    }

    @GetMapping("/colors")
    public List<ColorEntity> getColors() {
        return colorRepo.findAll();
    }

    @GetMapping("/materials")
    public List<MaterialEntity> getMaterials() {
        return materialRepo.findAll();
    }

    @GetMapping("/dimensions")
    public List<DimensionsEntity> getDimensions() {
        return dimensionsRepo.findAll();
    }

    @GetMapping("/ship-method")
    public List<ShipMethodEntity> getSm() {
        return smRepo.findAll();
    }

    private long getDiscountedProductPrice(ProductEntity product) {
        if (product == null || product.getPrice() == null)
            return 0L;
        long basePrice = product.getPrice();
        Integer discountPercent = product.getDiscountPercent();
        if (discountPercent != null && discountPercent > 0) {
            return Math.round(basePrice * (1 - discountPercent / 100.0));
        }
        return basePrice;
    }

    private void recalculateBillForOrder(Long orderId) {
        List<OderDetailEntity> allItems = orderDetailRepo.findByOrderId(orderId);
        long totalMoney = 0;
        long totalMoneyAfterSaleOff = 0;

        for (OderDetailEntity od : allItems) {
            long amount = od.getAmount() != null ? od.getAmount() : 0L;
            ProductEntity product = od.getProduct();
            long basePrice = product != null && product.getPrice() != null ? product.getPrice() : 0L;
            long discountedPrice = od.getPrice() != null ? od.getPrice() : getDiscountedProductPrice(product);

            totalMoney += basePrice * amount;
            totalMoneyAfterSaleOff += discountedPrice * amount;
        }

        List<BillEntity> bills = billRepo.findByOrderbill_Id(orderId);
        if (!bills.isEmpty()) {
            BillEntity bill = bills.get(0);
            bill.setTotalMoney(totalMoney);
            bill.setDiscount(Math.max(totalMoney - totalMoneyAfterSaleOff, 0L));
            bill.setTotalMoneyaftersaleoff(totalMoneyAfterSaleOff);
            billRepo.save(bill);
        }
    }

    @PostMapping("/create")
    @Transactional
    @SuppressWarnings("unchecked")
    public ResponseEntity<?> createOrder(@RequestBody Map<String, Object> payload) {
        try {
            Long userId = payload.get("userId") != null ? Long.valueOf(payload.get("userId").toString()) : null;
            if (userId == null)
                return ResponseEntity.badRequest().body("Thiếu thông tin người dùng");

            OderEntity order = new OderEntity();
            order.setCustomerName((String) payload.get("customerName"));
            order.setEmail((String) payload.get("email"));
            order.setGender((String) payload.get("gender"));
            order.setPhone((String) payload.get("phone"));
            order.setAddressO((String) payload.get("addressO"));
            order.setNoteO((String) payload.get("noteO"));
            order.setReceiverName((String) payload.get("receiverName"));
            order.setReceiverPhone((String) payload.get("receiverPhone"));

            Map<String, Object> mopMap = (Map<String, Object>) payload.get("methodofPayment");
            if (mopMap != null && mopMap.get("id") != null) {
                mopRepo.findById(Long.valueOf(mopMap.get("id").toString())).ifPresent(order::setMethodofPayment);
            }

            Map<String, Object> smMap = (Map<String, Object>) payload.get("shipMethod");
            if (smMap != null && smMap.get("id") != null) {
                smRepo.findById(Long.valueOf(smMap.get("id").toString())).ifPresent(order::setShipMethod);
            }

            userRepo.findById(userId).ifPresent(order::setUser);

            order = orderRepo.save(order);

            long totalMoney = 0;
            long totalAfterSale = 0;
            String voucherCode = (String) payload.get("voucherCode");
            VoucherEntity appliedVoucher = (voucherCode != null && !voucherCode.trim().isEmpty())
                    ? voucherRepo.findFirstByMaVoucher(voucherCode.trim()).orElse(null)
                    : null;

            List<OderDetailEntity> savedDetails = new ArrayList<>();

            if (payload.containsKey("cartItems") && payload.get("cartItems") instanceof List) {
                List<Map<String, Object>> itemsPayload = (List<Map<String, Object>>) payload.get("cartItems");
                for (Map<String, Object> itemMap : itemsPayload) {
                    Object productIdObj = itemMap.get("idProduct") != null ? itemMap.get("idProduct") : itemMap.get("productId");
                    if (productIdObj == null) {
                        System.err.println("WARN: Missing productId in item: " + itemMap);
                        continue;
                    }
                    Long productId = Long.valueOf(productIdObj.toString());
                    
                    ProductEntity product = productRepo.findById(productId)
                            .orElseThrow(() -> new RuntimeException("Sản phẩm không tồn tại: " + productId));

                    Object amountObj = itemMap.get("amountCD") != null ? itemMap.get("amountCD") : itemMap.get("amount");
                    long amount = amountObj != null ? Long.valueOf(amountObj.toString()) : 1;

                    Object priceObj = itemMap.get("productPrice") != null ? itemMap.get("productPrice") : itemMap.get("price");
                    long basePrice = priceObj != null ? Long.valueOf(priceObj.toString()) : (product.getPrice() != null ? product.getPrice() : 0);

                    long discountedPrice = basePrice;
                    if (product.getDiscountPercent() != null && product.getDiscountPercent() > 0) {
                        discountedPrice = Math.round(basePrice * (1 - product.getDiscountPercent() / 100.0));
                    }

                    OderDetailEntity od = new OderDetailEntity();
                    od.setOrder(order);
                    od.setProduct(product);
                    od.setAmount(amount);
                    od.setPrice(discountedPrice);

                    Object colorIdObj = itemMap.get("idColor") != null ? itemMap.get("idColor") : itemMap.get("colorId");
                    if (colorIdObj != null) {
                        colorRepo.findById(Long.valueOf(colorIdObj.toString())).ifPresent(od::setColor);
                    }
                    
                    Object materialIdObj = itemMap.get("idMaterial") != null ? itemMap.get("idMaterial") : itemMap.get("materialId");
                    if (materialIdObj != null) {
                        materialRepo.findById(Long.valueOf(materialIdObj.toString()))
                                .ifPresent(od::setMaterial);
                    }
                    
                    Object dimensionIdObj = itemMap.get("idD") != null ? itemMap.get("idD") : itemMap.get("dimensionId");
                    if (dimensionIdObj != null) {
                        dimensionsRepo.findById(Long.valueOf(dimensionIdObj.toString()))
                                .ifPresent(od::setDimensions);
                    }

                    orderDetailRepo.save(od);
                    savedDetails.add(od);
                    productStockService.deductStockAfterOrder(productId, amount);

                    long itemTotal = discountedPrice * amount;
                    totalMoney += (basePrice * amount);

                    if (appliedVoucher != null && product.getVoucher() != null &&
                            product.getVoucher().getId().equals(appliedVoucher.getId())) {
                        long voucherDiscount = Math.round(itemTotal * appliedVoucher.getDiscountPercent() / 100.0);
                        totalAfterSale += (itemTotal - voucherDiscount);
                    } else {
                        totalAfterSale += itemTotal;
                    }

                    cartDetailRepo.findActiveItemsByUserId(userId).stream()
                            .filter(cd -> cd.getProductcartdetail().getId().equals(productId))
                            .forEach(cartDetailRepo::delete);
                }
            } else {
                List<CartDetailEntity> cartItems = cartDetailRepo.findActiveItemsByUserId(userId);
                for (CartDetailEntity item : cartItems) {
                    ProductEntity product = item.getProductcartdetail();
                    long basePrice = product.getPrice();
                    long discountedPrice = basePrice;
                    if (product.getDiscountPercent() != null && product.getDiscountPercent() > 0) {
                        discountedPrice = Math.round(basePrice * (1 - product.getDiscountPercent() / 100.0));
                    }

                    long itemTotal = discountedPrice * item.getAmountCD();
                    totalMoney += (basePrice * item.getAmountCD());

                    if (appliedVoucher != null && product.getVoucher() != null &&
                            product.getVoucher().getId().equals(appliedVoucher.getId())) {
                        long voucherDiscount = Math.round(itemTotal * appliedVoucher.getDiscountPercent() / 100.0);
                        totalAfterSale += (itemTotal - voucherDiscount);
                    } else {
                        totalAfterSale += itemTotal;
                    }

                    OderDetailEntity od = new OderDetailEntity();
                    od.setOrder(order);
                    od.setProduct(product);
                    od.setAmount(item.getAmountCD());
                    od.setPrice(discountedPrice);
                    if (item.getColorEntity() != null)
                        od.setColor(item.getColorEntity());
                    if (item.getMaterialcartdetail() != null)
                        od.setMaterial(item.getMaterialcartdetail());
                    if (item.getDemensionsCartDetail() != null)
                        od.setDimensions(item.getDemensionsCartDetail());
                    orderDetailRepo.save(od);
                    savedDetails.add(od);
                    productStockService.deductStockAfterOrder(product.getId(), item.getAmountCD());
                    cartDetailRepo.delete(item);
                }
            }

            BillEntity bill = new BillEntity();
            bill.setOrderbill(order);
            bill.setCreateDate(new Date());
            bill.setTotalMoney(totalMoney);
            bill.setTotalMoneyaftersaleoff(totalAfterSale);
            bill.setDiscount(totalMoney - totalAfterSale);
            billStatusRepo.findById(1L).ifPresent(bill::setBill);
            billRepo.save(bill);

            // Gửi email bất đồng bộ
            final OderEntity finalOrder = order;
            final BillEntity finalBill = bill;
            final List<OderDetailEntity> finalDetails = savedDetails;
            CompletableFuture.runAsync(() -> sendOrderConfirmationEmail(finalOrder, finalBill, finalDetails));
            CompletableFuture.runAsync(() -> sendAdminNewOrderEmail(finalOrder, finalBill, finalDetails));

            List<ShopcartEntity> userCarts = shopcartRepo.findByUserSC_Id(userId);
            CartStatusEntity doneStatus = cartStatusRepo.findById(4L).orElse(null);
            if (doneStatus != null) {
                for (ShopcartEntity cart : userCarts) {
                    if (cart.getCartStatus() != null && cart.getCartStatus().getId() != 4L) {
                        cart.setCartStatus(doneStatus);
                        shopcartRepo.save(cart);
                    }
                }
            }

            return ResponseEntity.ok(java.util.Map.of(
                "message", "Đặt hàng thành công!",
                "orderId", order.getId(),
                "billId", bill.getId()
            ));
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.internalServerError().body("Lỗi: " + e.getMessage());
        }
    }

    private void sendOrderConfirmationEmail(OderEntity order, BillEntity bill, List<OderDetailEntity> details) {
        if (order.getEmail() == null || order.getEmail().trim().isEmpty())
            return;
        try {
            MimeMessage message = mailSender.createMimeMessage();
            message.setHeader("X-Priority", "1");
            message.setHeader("X-MSMail-Priority", "High");

            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(mailFrom, "HcShop");
            helper.setReplyTo(mailFrom, "HcShop Support");
            helper.setTo(order.getEmail());
            helper.setSubject("[HcShop] Xác nhận đơn hàng #" + order.getId() + " thành công");

            SimpleDateFormat df = new SimpleDateFormat("dd/MM/yyyy");
            String orderDate = df.format(new Date());

            StringBuilder html = new StringBuilder();
            html.append(
                    "<!DOCTYPE html><html lang='vi'><head><meta charset='UTF-8'></head><body style='background-color: #f3f4f6; padding: 20px;'>");
            html.append(
                    "<div style='font-family: Arial, sans-serif; max-width: 650px; margin: 0 auto; border: 1px solid #e2e8f0; border-radius: 8px; padding: 30px; background-color: #ffffff;'>");
            html.append(
                    "<h2 style='color: #15803d; text-align: center; margin-bottom: 20px;'>Xác Nhận Đặt Hàng Thành Công</h2>");
            html.append("<p style='font-size: 15px; color: #333;'><b>Chào ").append(order.getCustomerName())
                    .append(",</b></p>");
            html.append(
                    "<p style='font-size: 15px; color: #555; line-height: 1.5;'>Cảm ơn bạn đã tin tưởng và mua sắm tại <b>Hc Shop</b>. Đơn hàng của bạn đã được ghi nhận và đang được xử lý.</p>");

            html.append(
                    "<div style='background-color: #f8fafc; padding: 20px; border-radius: 8px; margin-bottom: 25px; border: 1px solid #f1f5f9;'>");
            html.append(
                    "<h3 style='margin-top: 0; border-bottom: 1px solid #e2e8f0; padding-bottom: 12px; color: #1e293b; font-size: 16px;'>Thông tin đơn hàng</h3>");
            html.append(
                    "<p style='margin: 8px 0; color: #475569;'><b style='color: #1e293b; display: inline-block; width: 180px;'>Mã đơn hàng:</b> #HD")
                    .append(order.getId()).append("</p>");
            html.append(
                    "<p style='margin: 8px 0; color: #475569;'><b style='color: #1e293b; display: inline-block; width: 180px;'>Ngày đặt:</b> ")
                    .append(orderDate).append("</p>");
            html.append(
                    "<p style='margin: 8px 0; color: #475569;'><b style='color: #1e293b; display: inline-block; width: 180px;'>Phương thức thanh toán:</b> ")
                    .append(order.getMethodofPayment() != null ? order.getMethodofPayment().getName_mop()
                            : "Thanh toán khi nhận hàng")
                    .append("</p>");
            html.append(
                    "<p style='margin: 8px 0; color: #475569;'><b style='color: #1e293b; display: inline-block; width: 180px;'>Phương thức giao nhận:</b> ")
                    .append(order.getShipMethod() != null ? order.getShipMethod().getNameSM() : "Giao tận nơi")
                    .append("</p>");
            html.append(
                    "<p style='margin: 8px 0; color: #475569;'><b style='color: #1e293b; display: inline-block; width: 180px;'>Dịch vụ vận chuyển:</b> Standard Delivery</p>");
            html.append("</div>");

            html.append(
                    "<div style='background-color: #f8fafc; padding: 20px; border-radius: 8px; margin-bottom: 25px; border: 1px solid #f1f5f9;'>");
            html.append(
                    "<h3 style='margin-top: 0; border-bottom: 1px solid #e2e8f0; padding-bottom: 12px; color: #1e293b; font-size: 16px;'>Thông tin giao hàng</h3>");
            html.append(
                    "<p style='margin: 8px 0; color: #475569;'><b style='color: #1e293b; display: inline-block; width: 120px;'>Tên khách hàng:</b> ")
                    .append(order.getReceiverName() != null && !order.getReceiverName().trim().isEmpty()
                            ? order.getReceiverName()
                            : order.getCustomerName())
                    .append("</p>");
            html.append(
                    "<p style='margin: 8px 0; color: #475569;'><b style='color: #1e293b; display: inline-block; width: 120px;'>Số điện thoại:</b> ")
                    .append(order.getReceiverPhone() != null && !order.getReceiverPhone().trim().isEmpty()
                            ? order.getReceiverPhone()
                            : order.getPhone())
                    .append("</p>");
            html.append(
                    "<p style='margin: 8px 0; color: #475569;'><b style='color: #1e293b; display: inline-block; width: 120px;'>Email:</b> <a href='mailto:")
                    .append(order.getEmail()).append("' style='color: #2563eb; text-decoration: none;'>")
                    .append(order.getEmail()).append("</a></p>");
            html.append(
                    "<p style='margin: 8px 0; color: #475569;'><b style='color: #1e293b; display: inline-block; width: 120px;'>Địa chỉ:</b> ")
                    .append(order.getAddressO()).append("</p>");
            html.append("</div>");

            html.append("<table style='width: 100%; border-collapse: collapse; margin-bottom: 25px;'>");
            html.append("<thead><tr style='border-bottom: 2px solid #e2e8f0; text-align: left; color: #1e293b;'>");
            html.append(
                    "<th style='padding: 12px 0;'>Sản phẩm</th><th style='padding: 12px 0; text-align: center;'>SL</th><th style='padding: 12px 0; text-align: right;'>Giá</th>");
            html.append("</tr></thead><tbody>");

            DecimalFormat formatter = new DecimalFormat("#,###");

            for (OderDetailEntity item : details) {
                String name = (item.getProduct() != null) ? item.getProduct().getName() : "Sản phẩm đã bị xóa";
                html.append("<tr style='border-bottom: 1px solid #f1f5f9; color: #334155;'>");
                html.append("<td style='padding: 15px 0; font-weight: 500;'>").append(name);
                if (item.getColor() != null)
                    html.append(" (").append(item.getColor().getNameColor()).append(")");
                html.append("</td>");
                html.append("<td style='padding: 15px 0; text-align: center; font-weight: 500;'>")
                        .append(item.getAmount()).append("</td>");
                html.append("<td style='padding: 15px 0; text-align: right; font-weight: 500;'>")
                        .append(formatter.format(item.getPrice())).append("đ</td>");
                html.append("</tr>");
            }
            html.append("</tbody></table>");

            html.append("<table style='width: 100%; text-align: right; margin-bottom: 30px; font-size: 15px;'>");
            html.append(
                    "<tr><td style='padding: 6px 0; color: #475569;'><b>Tạm tính:</b></td><td style='width: 150px; color: #334155; font-weight: bold;'>")
                    .append(formatter.format(bill.getTotalMoney())).append("đ</td></tr>");
            html.append(
                    "<tr><td style='padding: 6px 0; color: #475569;'><b>Giảm giá:</b></td><td style='width: 150px; color: #ef4444; font-weight: bold;'>-")
                    .append(formatter.format(bill.getDiscount())).append("đ</td></tr>");
            html.append(
                    "<tr><td style='padding: 12px 0; font-size: 18px; color: #1e293b;'><b>Tổng cộng:</b></td><td style='width: 150px; color: #15803d; font-size: 18px; font-weight: bold;'>")
                    .append(formatter.format(bill.getTotalMoneyaftersaleoff())).append("đ</td></tr>");
            html.append("</table>");

            html.append("<div style='text-align: center; margin-top: 30px;'>");
            html.append("<a href='http://localhost:5173/order-invoice/").append(bill.getId()).append(
                    "?download=true' style='background-color: #22c55e; color: white; padding: 12px 25px; text-decoration: none; border-radius: 6px; font-weight: bold; display: inline-block; box-shadow: 0 4px 6px -1px rgba(34, 197, 94, 0.4);'>Tải file PDF</a>");
            html.append("</div>");

            html.append("</div></body></html>");

            helper.setText(html.toString(), true);
            mailSender.send(message);

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void sendAdminNewOrderEmail(OderEntity order, BillEntity bill, List<OderDetailEntity> details) {
        try {
            List<UserEntity> admins = userRepo.findAdmins();
            if (admins == null || admins.isEmpty())
                return;

            final String mailSubj = "[HcShop Admin] Đơn hàng mới #HD" + order.getId() + " từ "
                    + order.getCustomerName();
            SimpleDateFormat df = new SimpleDateFormat("HH:mm:ss dd/MM/yyyy");
            String orderDate = df.format(new Date());
            DecimalFormat formatter = new DecimalFormat("#,###");

            StringBuilder productRows = new StringBuilder();
            for (OderDetailEntity item : details) {
                String name = (item.getProduct() != null) ? item.getProduct().getName() : "Sản phẩm đã bị xóa";
                productRows.append("<tr style='border-bottom: 1px solid #f1f5f9;'>")
                        .append("<td style='padding: 12px 0; color: #334155;'>")
                        .append(name);
                if (item.getColor() != null)
                    productRows.append("<br><small style='color: #64748b;'>Màu: ")
                            .append(item.getColor().getNameColor()).append("</small>");
                if (item.getDimensions() != null)
                    productRows.append("<small style='color: #64748b;'> - Kích cỡ: ")
                            .append(item.getDimensions().getNameD()).append("</small>");
                productRows.append("</td>")
                        .append("<td style='padding: 12px 0; text-align: center; color: #334155;'>")
                        .append(item.getAmount()).append("</td>")
                        .append("<td style='padding: 12px 0; text-align: right; color: #334155;'>")
                        .append(formatter.format(item.getPrice())).append("đ</td>")
                        .append("</tr>");
            }

            String htmlBody = "<!DOCTYPE html><html lang='vi'><head><meta charset='UTF-8'></head><body style='background-color: #f1f5f9; padding: 20px;'>"
                    +
                    "<div style='font-family: Arial, sans-serif; max-width: 680px; margin: 0 auto; border: 1px solid #e2e8f0; border-radius: 10px; overflow: hidden;'>"
                    +
                    "<div style='background: linear-gradient(135deg, #1e40af 0%, #1d4ed8 100%); padding: 28px 30px; text-align: center;'>"
                    +
                    "<h2 style='color: white; margin: 0; font-size: 22px; letter-spacing: 0.5px;'>Thông Báo Đơn Hàng Mới</h2>"
                    +
                    "</div>" +
                    "<div style='padding: 30px; background-color: #ffffff;'>" +
                    "<p style='font-size: 15px; color: #334155;'>Chào Admin,</p>" +
                    "<p style='font-size: 15px; color: #334155;'>Hệ thống vừa ghi nhận một đơn hàng mới từ khách hàng <b style='color: #1e40af;'>"
                    + order.getCustomerName().toUpperCase() + "</b>.</p>" +
                    "<div style='background-color: #f8fafc; padding: 20px; border-radius: 8px; margin-bottom: 20px; border-left: 4px solid #1d4ed8;'>"
                    +
                    "<h3 style='margin: 0 0 15px 0; color: #1e293b; font-size: 15px;'>Chi tiết đơn hàng</h3>" +
                    "<p style='margin: 6px 0; color: #475569;'><b style='color: #1e293b; display: inline-block; width: 200px;'>Mã đơn hàng:</b> #HD"
                    + order.getId() + "</p>" +
                    "<p style='margin: 6px 0; color: #475569;'><b style='color: #1e293b; display: inline-block; width: 200px;'>Ngày đặt:</b> "
                    + orderDate + "</p>" +
                    "<p style='margin: 6px 0; color: #475569;'><b style='color: #1e293b; display: inline-block; width: 200px;'>Phương thức thanh toán:</b> "
                    + (order.getMethodofPayment() != null ? order.getMethodofPayment().getName_mop() : "Không rõ")
                    + "</p>" +
                    "</div>" +
                    "<div style='background-color: #f8fafc; padding: 20px; border-radius: 8px; margin-bottom: 20px;'>" +
                    "<h3 style='margin: 0 0 15px 0; color: #1e293b; font-size: 15px;'>Thông tin khách hàng</h3>" +
                    "<p style='margin: 6px 0; color: #475569;'><b style='color: #1e293b; display: inline-block; width: 120px;'>Họ tên:</b> "
                    + order.getCustomerName() + "</p>" +
                    "<p style='margin: 6px 0; color: #475569;'><b style='color: #1e293b; display: inline-block; width: 120px;'>Số điện thoại:</b> "
                    + (order.getPhone() != null ? order.getPhone() : "---") + "</p>" +
                    "<p style='margin: 6px 0; color: #475569;'><b style='color: #1e293b; display: inline-block; width: 120px;'>Email:</b> "
                    + (order.getEmail() != null ? order.getEmail() : "---") + "</p>" +
                    "<p style='margin: 6px 0; color: #475569;'><b style='color: #1e293b; display: inline-block; width: 110px;'>Địa chỉ:</b> "
                    + (order.getAddressO() != null ? order.getAddressO() : "---") + "</p>" +
                    "<p style='margin: 6px 0; color: #475569;'><b style='color: #1e293b; display: inline-block; width: 110px;'>Ghi chú:</b> "
                    + (order.getNoteO() != null && !order.getNoteO().isBlank() ? order.getNoteO() : "Không có") + "</p>"
                    +
                    "</div>" +
                    "<table style='width: 100%; border-collapse: collapse; margin-bottom: 20px;'>" +
                    "<thead><tr style='background-color: #f1f5f9; border-bottom: 2px solid #e2e8f0;'>" +
                    "<th style='padding: 12px 0; text-align: left; color: #1e293b; font-size: 13px;'>Sản phẩm</th>" +
                    "<th style='padding: 12px 0; text-align: center; color: #1e293b; font-size: 13px;'>SL</th>" +
                    "<th style='padding: 12px 0; text-align: right; color: #1e293b; font-size: 13px;'>Giá</th>" +
                    "</tr></thead>" +
                    "<tbody>" + productRows.toString() + "</tbody></table>" +
                    "<table style='width: 100%; text-align: right; margin-bottom: 25px;'>" +
                    "<tr><td style='padding: 5px 0; color: #64748b;'>Tạm tính:</td><td style='width: 130px; font-weight: bold; color: #334155;'>"
                    + formatter.format(bill.getTotalMoney()) + "đ</td></tr>" +
                    (bill.getDiscount() != null && bill.getDiscount() > 0
                            ? "<tr><td style='padding: 5px 0; color: #64748b;'>Giảm giá:</td><td style='width: 130px; font-weight: bold; color: #ef4444;'>-"
                                    + formatter.format(bill.getDiscount()) + "đ</td></tr>"
                            : "")
                    +
                    "<tr><td style='padding: 10px 0; font-size: 16px; font-weight: bold; color: #1e293b;'>Tổng cộng:</td><td style='width: 130px; font-size: 16px; font-weight: bold; color: #dc2626;'>"
                    + formatter.format(bill.getTotalMoneyaftersaleoff()) + "đ</td></tr>" +
                    "</table>" +
                    "<div style='text-align: center; padding-top: 10px;'>" +
                    "<a href='http://localhost:5173/admin/bills' style='background-color: #1d4ed8; color: white; padding: 13px 30px; text-decoration: none; border-radius: 6px; font-weight: bold; display: inline-block;'>Xem Chi Tiết Tại Dashboard</a>"
                    +
                    "</div>" +
                    "<p style='text-align: center; color: #94a3b8; font-size: 12px; margin-top: 25px;'>Hệ thống thông báo tự động bởi HcShop.</p>"
                    +
                    "</div></div></body></html>";

            for (UserEntity adminUser : admins) {
                if (adminUser.getEmail() == null || adminUser.getEmail().isBlank())
                    continue;
                final String adminEmailAdd = adminUser.getEmail();
                CompletableFuture.runAsync(() -> {
                    try {
                        MimeMessage message = mailSender.createMimeMessage();
                        message.setHeader("X-Priority", "1");
                        MimeMessageHelper adminHelper = new MimeMessageHelper(message, true, "UTF-8");
                        adminHelper.setFrom(mailFrom, "HcShop System");
                        adminHelper.setReplyTo(mailFrom, "No Reply");
                        adminHelper.setTo(adminEmailAdd);
                        adminHelper.setSubject(mailSubj);
                        adminHelper.setText(htmlBody, true);
                        mailSender.send(message);
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
                });
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @PostMapping("/admin/update/{id}")
    @Transactional
    public ResponseEntity<?> updateOrder(@PathVariable Long id, @RequestBody Map<String, Object> payload) {
        try {
            OderEntity order = orderRepo.findById(id)
                    .orElseThrow(() -> new RuntimeException("Không tìm thấy đơn hàng"));

            if (payload.containsKey("customerName"))
                order.setCustomerName(payload.get("customerName").toString());
            if (payload.containsKey("phone"))
                order.setPhone(payload.get("phone").toString());
            if (payload.containsKey("email"))
                order.setEmail(payload.get("email").toString());
            if (payload.containsKey("addressO"))
                order.setAddressO(payload.get("addressO").toString());
            if (payload.containsKey("receiverName"))
                order.setReceiverName(
                        payload.get("receiverName") != null ? payload.get("receiverName").toString() : null);
            if (payload.containsKey("receiverPhone"))
                order.setReceiverPhone(
                        payload.get("receiverPhone") != null ? payload.get("receiverPhone").toString() : null);

            order.setUpdatedDate(new java.util.Date());
            orderRepo.save(order);
            return ResponseEntity.ok("Cập nhật đơn hàng thành công");
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Lỗi: " + e.getMessage());
        }
    }

    @DeleteMapping("/admin/delete/{id}")
    @Transactional
    public ResponseEntity<?> deleteOrder(@PathVariable Long id) {
        try {
            OderEntity order = orderRepo.findById(id).orElse(null);
            if (order == null) {
                return ResponseEntity.status(404).body("Đơn hàng không tồn tại");
            }

            List<OderDetailEntity> items = orderDetailRepo.findByOrderId(id);
            List<BillEntity> bills = billRepo.findByOrderbill_Id(id);
            BillEntity bill = bills.isEmpty() ? null : bills.get(0);
            
            String statusName = (bill != null && bill.getBill() != null)
                    ? bill.getBill().getNameBS()
                    : "N/A";
            long orderDiscount = (bill != null)
                    ? (bill.getDiscount() != null ? bill.getDiscount() : 0)
                    : 0;

            // 1. Lưu lịch sử xóa và Khôi phục kho
            for (OderDetailEntity item : items) {
                // Khôi phục kho
                if (item.getProduct() != null) {
                    productStockService.addStockAfterCancel(item.getProduct().getId(), item.getAmount());
                }

                OrderDeleteHistoryEntity history = OrderDeleteHistoryEntity.builder()
                        .orderId(order.getId().toString())
                        .productName(item.getProduct() != null ? item.getProduct().getName() : "Sản phẩm đã xóa")
                        .amount(item.getAmount())
                        .price(item.getPrice())
                        .discount(orderDiscount)
                        .dimensions(item.getDimensions() != null ? item.getDimensions().getNameD() : null)
                        .color(item.getColor() != null ? item.getColor().getNameColor() : null)
                        .material(item.getMaterial() != null ? item.getMaterial().getNameMaterial() : null)
                        .customerName(order.getCustomerName())
                        .phone(order.getPhone())
                        .statusName(statusName)
                        .orderCreatedDate(order.getCreatedDate())
                        .orderUpdatedDate(order.getUpdatedDate())
                        .build();
                deleteHistoryRepo.save(history);
            }

            // 2. Gửi email thông báo hủy đơn trước khi xóa dữ liệu (bất đồng bộ)
            final OderEntity finalOrder = order;
            final BillEntity finalBill = bill;
            final List<OderDetailEntity> finalItems = new ArrayList<>(items);
            CompletableFuture.runAsync(() -> sendOrderCancellationEmail(finalOrder, finalBill, finalItems));
            CompletableFuture.runAsync(() -> sendAdminOrderCancellationEmail(finalOrder, finalBill, finalItems));

            // 3. Xóa dữ liệu liên quan
            billRepo.deleteByOrderId(id);
            orderDetailRepo.deleteByOrderId(id);
            orderRepo.deleteById(id);

            return ResponseEntity.ok("Đã hủy đơn hàng và khôi phục kho thành công");
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500).body("Lỗi khi hủy đơn hàng: " + e.getMessage());
        }
    }

    private void sendOrderCancellationEmail(OderEntity order, BillEntity bill, List<OderDetailEntity> details) {
        if (order.getEmail() == null || order.getEmail().trim().isEmpty())
            return;
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(mailFrom, "HcShop");
            helper.setTo(order.getEmail());
            helper.setSubject("[HcShop] Thông báo hủy đơn hàng #" + (order.getId() != null ? "HD" + order.getId() : "N/A"));

            SimpleDateFormat df = new SimpleDateFormat("dd/MM/yyyy");
            String orderDate = order.getCreatedDate() != null ? df.format(order.getCreatedDate()) : df.format(new Date());
            DecimalFormat formatter = new DecimalFormat("#,###");

            StringBuilder html = new StringBuilder();
            html.append("<!DOCTYPE html><html lang='vi'><head><meta charset='UTF-8'></head>");
            html.append("<body style='background-color: #f3f4f6; padding: 20px; font-family: Arial, sans-serif;'>");
            html.append("<div style='max-width: 600px; margin: 0 auto; border: 1px solid #e2e8f0; border-radius: 8px; padding: 30px; background-color: #ffffff;'>");
            
            // Title
            html.append("<h2 style='color: #dc2626; text-align: center; margin-bottom: 25px;'>Thông Báo Hủy Đơn Hàng</h2>");
            
            // Greeting
            html.append("<p style='font-size: 15px; color: #333;'>Chào <b>").append(order.getCustomerName()).append(",</b></p>");
            html.append("<p style='font-size: 15px; color: #444; line-height: 1.5;'>Đơn hàng <b>HD").append(order.getId()).append("</b> của bạn đã được hủy thành công trên hệ thống <b>HcShop</b>.</p>");

            // Box 1: Thông tin đơn hàng
            html.append("<div style='background-color: #f8fafc; padding: 20px; border-radius: 8px; margin-top: 25px; border: 1px solid #f1f5f9;'>");
            html.append("<h3 style='margin: 0 0 15px 0; border-bottom: 1px solid #e2e8f0; padding-bottom: 10px; color: #1e293b; font-size: 16px;'>Thông tin đơn hàng</h3>");
            html.append("<p style='margin: 8px 0; color: #475569; font-size: 14px;'><b style='color: #1e293b; display: inline-block; width: 160px;'>Mã đơn hàng:</b> HD").append(order.getId()).append("</p>");
            html.append("<p style='margin: 8px 0; color: #475569; font-size: 14px;'><b style='color: #1e293b; display: inline-block; width: 160px;'>Ngày đặt:</b> ").append(orderDate).append("</p>");
            html.append("<p style='margin: 8px 0; color: #475569; font-size: 14px;'><b style='color: #1e293b; display: inline-block; width: 160px;'>Phương thức thanh toán:</b> ").append(order.getMethodofPayment() != null ? order.getMethodofPayment().getName_mop() : "Thanh toán khi nhận hàng (COD)").append("</p>");
            html.append("<p style='margin: 8px 0; color: #475569; font-size: 14px;'><b style='color: #1e293b; display: inline-block; width: 160px;'>Phương thức giao nhận:</b> ").append(order.getShipMethod() != null ? order.getShipMethod().getNameSM() : "Giao tận nơi").append("</p>");
            html.append("<p style='margin: 8px 0; color: #475569; font-size: 14px;'><b style='color: #1e293b; display: inline-block; width: 160px;'>Dịch vụ vận chuyển:</b> Standard Delivery</p>");
            html.append("</div>");

            // Box 2: Thông tin giao hàng
            html.append("<div style='background-color: #f8fafc; padding: 20px; border-radius: 8px; margin-top: 20px; border: 1px solid #f1f5f9;'>");
            html.append("<h3 style='margin: 0 0 15px 0; border-bottom: 1px solid #e2e8f0; padding-bottom: 10px; color: #1e293b; font-size: 16px;'>Thông tin giao hàng</h3>");
            html.append("<p style='margin: 8px 0; color: #475569; font-size: 14px;'><b style='color: #1e293b; display: inline-block; width: 130px;'>Tên khách hàng:</b> ").append(order.getReceiverName() != null ? order.getReceiverName() : order.getCustomerName()).append("</p>");
            html.append("<p style='margin: 8px 0; color: #475569; font-size: 14px;'><b style='color: #1e293b; display: inline-block; width: 130px;'>Số điện thoại:</b> ").append(order.getReceiverPhone() != null ? order.getReceiverPhone() : order.getPhone()).append("</p>");
            html.append("<p style='margin: 8px 0; color: #475569; font-size: 14px;'><b style='color: #1e293b; display: inline-block; width: 130px;'>Email:</b> <a href='mailto:").append(order.getEmail()).append("' style='color: #2563eb; text-decoration: none;'>").append(order.getEmail()).append("</a></p>");
            html.append("<p style='margin: 8px 0; color: #475569; font-size: 14px;'><b style='color: #1e293b; display: inline-block; width: 130px;'>Địa chỉ:</b> ").append(order.getAddressO()).append("</p>");
            html.append("</div>");

            // Product Table
            html.append("<table style='width: 100%; border-collapse: collapse; margin-top: 25px;'>");
            html.append("<thead><tr style='border-bottom: 2px solid #e2e8f0; text-align: left; color: #1e293b; font-size: 14px;'>");
            html.append("<th style='padding: 12px 0;'>Sản phẩm</th><th style='padding: 12px 0; text-align: center;'>SL</th><th style='padding: 12px 0; text-align: right;'>Giá</th></tr></thead>");
            html.append("<tbody>");
            for (OderDetailEntity item : details) {
                html.append("<tr style='border-bottom: 1px solid #f1f5f9; color: #334155; font-size: 14px;'>");
                html.append("<td style='padding: 12px 0;'>").append(item.getProduct() != null ? item.getProduct().getName() : "Sản phẩm").append("</td>");
                html.append("<td style='padding: 12px 0; text-align: center;'>").append(item.getAmount()).append("</td>");
                html.append("<td style='padding: 12px 0; text-align: right;'>").append(formatter.format(item.getPrice() * item.getAmount())).append("đ</td>");
                html.append("</tr>");
            }
            html.append("</tbody></table>");

            // Totals
            if (bill != null) {
                html.append("<table style='width: 100%; text-align: right; margin-top: 15px; font-size: 14px;'>");
                html.append("<tr><td style='padding: 5px 0; color: #475569;'><b>Tạm tính:</b></td><td style='width: 120px; font-weight: bold;'>").append(formatter.format(bill.getTotalMoney())).append("đ</td></tr>");
                if (bill.getDiscount() != null && bill.getDiscount() > 0) {
                    html.append("<tr><td style='padding: 5px 0; color: #475569;'><b>Giảm giá:</b></td><td style='width: 120px; color: #dc2626; font-weight: bold;'>-").append(formatter.format(bill.getDiscount())).append("đ</td></tr>");
                }
                html.append("<tr><td style='padding: 10px 0; font-size: 16px; color: #1e293b;'><b>Tổng cộng:</b></td><td style='width: 120px; color: #dc2626; font-size: 18px; font-weight: bold;'>").append(formatter.format(bill.getTotalMoneyaftersaleoff())).append("đ</td></tr>");
                html.append("</table>");
            }

            // Button
            if (bill != null) {
                html.append("<div style='text-align: center; margin-top: 35px;'>");
                html.append("<a href='http://localhost:5173/order-invoice/").append(bill.getId()).append("' style='background-color: #dc3545; color: white; padding: 12px 30px; text-decoration: none; border-radius: 6px; font-weight: bold; display: inline-block;'>Xem Hóa Đơn Hủy</a>");
                html.append("</div>");
            }

            // Footer
            html.append("<p style='font-size: 13px; color: #64748b; line-height: 1.6; margin-top: 40px;'>");
            html.append("Nếu đây là một sự nhầm lẫn hoặc bạn muốn đặt lại sản phẩm, vui lòng truy cập website của chúng tôi.<br>");
            html.append("Cảm ơn bạn đã quan tâm đến dịch vụ của HcShop.");
            html.append("</p>");
            
            html.append("<p style='font-size: 12px; color: #94a3b8; text-align: center; border-top: 1px solid #f1f5f9; padding-top: 15px; margin-top: 20px;'>");
            html.append("Đây là email tự động, vui lòng không trả lời email này.");
            html.append("</p>");

            html.append("</div></body></html>");

            helper.setText(html.toString(), true);
            mailSender.send(message);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private void sendAdminOrderCancellationEmail(OderEntity order, BillEntity bill, List<OderDetailEntity> details) {
        try {
            List<UserEntity> admins = userRepo.findAdmins();
            if (admins == null || admins.isEmpty())
                return;

            final String mailSubj = "[HcShop Admin] THÔNG BÁO HỦY ĐƠN HÀNG #HD" + order.getId();
            SimpleDateFormat df = new SimpleDateFormat("HH:mm:ss dd/MM/yyyy");
            String cancelDate = df.format(new Date());
            DecimalFormat formatter = new DecimalFormat("#,###");

            StringBuilder productRows = new StringBuilder();
            for (OderDetailEntity item : details) {
                productRows.append("<tr style='border-bottom: 1px solid #f1f5f9; color: #334155;'>");
                productRows.append("<td style='padding: 12px 0;'>").append(item.getProduct() != null ? item.getProduct().getName() : "Sản phẩm").append("</td>");
                productRows.append("<td style='padding: 12px 0; text-align: center;'>").append(item.getAmount()).append("</td>");
                productRows.append("<td style='padding: 12px 0; text-align: right;'>").append(formatter.format(item.getPrice() * item.getAmount())).append("đ</td>");
                productRows.append("</tr>");
            }

            StringBuilder html = new StringBuilder();
            html.append("<!DOCTYPE html><html lang='vi'><head><meta charset='UTF-8'></head>");
            html.append("<body style='background-color: #f1f5f9; padding: 20px; font-family: Arial, sans-serif;'>");
            html.append("<div style='max-width: 600px; margin: 0 auto; border: 1px solid #e2e8f0; border-radius: 10px; overflow: hidden; background-color: #ffffff; box-shadow: 0 4px 6px -1px rgba(0, 0, 0, 0.1);'>");
            
            // Header
            html.append("<div style='background-color: #dc2626; padding: 25px; text-align: center; color: white;'>");
            html.append("<h2 style='margin: 0; font-size: 22px; letter-spacing: 0.5px;'>ĐƠN HÀNG ĐÃ BỊ HỦY</h2>");
            html.append("</div>");

            html.append("<div style='padding: 30px;'>");
            html.append("<p style='font-size: 15px; color: #334155;'>Chào Admin,</p>");
            html.append("<p style='font-size: 15px; color: #334155;'>Hệ thống vừa ghi nhận một yêu cầu <b>hủy đơn hàng</b> từ phía người dùng.</p>");

            // Info Box
            html.append("<div style='background-color: #f8fafc; padding: 20px; border-radius: 8px; margin-top: 20px; border-left: 4px solid #dc2626;'>");
            html.append("<h3 style='margin: 0 0 15px 0; color: #1e293b; font-size: 15px; border-bottom: 1px solid #e2e8f0; padding-bottom: 10px;'>Chi tiết đơn hàng</h3>");
            html.append("<p style='margin: 8px 0; color: #475569; font-size: 14px;'><b style='color: #1e293b; display: inline-block; width: 150px;'>Mã đơn hàng:</b> HD").append(order.getId()).append("</p>");
            html.append("<p style='margin: 8px 0; color: #475569; font-size: 14px;'><b style='color: #1e293b; display: inline-block; width: 150px;'>Khách hàng:</b> ").append(order.getCustomerName()).append("</p>");
            html.append("<p style='margin: 8px 0; color: #475569; font-size: 14px;'><b style='color: #1e293b; display: inline-block; width: 150px;'>Số điện thoại:</b> ").append(order.getPhone()).append("</p>");
            html.append("<p style='margin: 8px 0; color: #475569; font-size: 14px;'><b style='color: #1e293b; display: inline-block; width: 150px;'>Thời gian hủy:</b> ").append(cancelDate).append("</p>");
            html.append("</div>");

            // Products list
            html.append("<table style='width: 100%; border-collapse: collapse; margin-top: 25px;'>");
            html.append("<thead><tr style='border-bottom: 2px solid #e2e8f0; text-align: left; color: #1e293b; font-size: 14px;'>");
            html.append("<th style='padding: 12px 0;'>Sản phẩm</th><th style='padding: 12px 0; text-align: center;'>SL</th><th style='padding: 12px 0; text-align: right;'>Giá</th></tr></thead>");
            html.append("<tbody>").append(productRows).append("</tbody></table>");

            // Refund Total
            if (bill != null) {
                html.append("<div style='margin-top: 20px; text-align: right; border-top: 1px solid #f1f5f9; padding-top: 15px;'>");
                html.append("<p style='margin: 0; color: #475569; font-size: 14px;'><b>Tạm tính:</b> ").append(formatter.format(bill.getTotalMoney())).append("đ</p>");
                if (bill.getDiscount() != null && bill.getDiscount() > 0) {
                    html.append("<p style='margin: 5px 0; color: #dc2626; font-size: 14px;'><b>Giảm giá:</b> -").append(formatter.format(bill.getDiscount())).append("đ</p>");
                }
                html.append("<p style='margin: 10px 0 0 0; color: #dc2626; font-size: 18px; font-weight: bold;'>Giá trị hoàn lại: ").append(formatter.format(bill.getTotalMoneyaftersaleoff())).append("đ</p>");
                html.append("</div>");
            }

            html.append("<div style='margin-top: 30px; padding-top: 20px; border-top: 1px solid #f1f5f9; text-align: center;'>");
            html.append("<a href='http://localhost:5173/admin/bills' style='background-color: #1e293b; color: white; padding: 12px 25px; text-decoration: none; border-radius: 6px; font-weight: bold; font-size: 14px;'>Quản Lý Đơn Hàng</a>");
            html.append("</div>");

            html.append("</div>"); // padding div
            html.append("<div style='background-color: #f8fafc; padding: 15px; text-align: center; color: #94a3b8; font-size: 12px;'>Đây là email thông báo tự động từ hệ thống HcShop.</div>");
            html.append("</div></body></html>");

            for (UserEntity admin : admins) {
                if (admin.getEmail() != null && !admin.getEmail().isBlank()) {
                    MimeMessage message = mailSender.createMimeMessage();
                    MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
                    helper.setFrom(mailFrom, "HcShop System");
                    helper.setTo(admin.getEmail());
                    helper.setSubject(mailSubj);
                    helper.setText(html.toString(), true);
                    mailSender.send(message);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @GetMapping("/admin/delete-history")
    public PageResponse<OrderDeleteHistoryEntity> getDeleteHistory(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "") String search,
            @RequestParam(defaultValue = "deletedDate,desc") String sort) {

        String[] sortParts = sort.split(",");
        Sort sortObj = Sort.by(sortParts[1].equalsIgnoreCase("desc") ? Sort.Direction.DESC : Sort.Direction.ASC,
                sortParts[0]);
        Pageable pageable = PageRequest.of(page, size, sortObj);

        if (search.isEmpty()) {
            return PageResponse.of(deleteHistoryRepo.findAll(pageable));
        } else {
            return PageResponse.of(deleteHistoryRepo.findBySearch(search, pageable));
        }
    }

    @DeleteMapping("/admin/delete-history/{id}")
    public ResponseEntity<?> deleteHistoryItem(@PathVariable Long id) {
        deleteHistoryRepo.deleteById(id);
        return ResponseEntity.ok("Đã xóa lịch sử thành công");
    }

    @GetMapping("/admin/delete-history/export-excel")
    public void exportDeleteHistoryToExcel(HttpServletResponse response) throws IOException {
        response.setContentType("application/octet-stream");
        String headerKey = "Content-Disposition";
        String headerValue = "attachment; filename=delete_order_history.xlsx";
        response.setHeader(headerKey, headerValue);

        List<OrderDeleteHistoryEntity> listHistory = deleteHistoryRepo
                .findAll(Sort.by(Sort.Direction.DESC, "deletedDate"));

        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("Lịch sử xóa đơn hàng");

        CellStyle headerStyle = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        headerStyle.setFont(font);
        headerStyle.setAlignment(HorizontalAlignment.CENTER);
        headerStyle.setFillForegroundColor(IndexedColors.LIGHT_GREEN.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        headerStyle.setBorderBottom(BorderStyle.THIN);
        headerStyle.setBorderTop(BorderStyle.THIN);
        headerStyle.setBorderRight(BorderStyle.THIN);
        headerStyle.setBorderLeft(BorderStyle.THIN);

        Row headerRow = sheet.createRow(0);
        String[] headers = {
                "STT", "ID Đơn", "Tên sản phẩm", "SL", "Giá trị", "Giảm giá",
                "Kích cỡ", "Màu sắc", "Chất liệu", "Khách hàng", "SĐT", "Trạng thái",
                "Ngày tạo", "Ngày sửa", "Ngày xóa"
        };
        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }

        CellStyle normalBorder = workbook.createCellStyle();
        normalBorder.setBorderBottom(BorderStyle.THIN);
        normalBorder.setBorderTop(BorderStyle.THIN);
        normalBorder.setBorderRight(BorderStyle.THIN);
        normalBorder.setBorderLeft(BorderStyle.THIN);

        CellStyle currencyStyle = workbook.createCellStyle();
        DataFormat df = workbook.createDataFormat();
        currencyStyle.setDataFormat(df.getFormat("#,##0"));
        currencyStyle.setBorderBottom(BorderStyle.THIN);
        currencyStyle.setBorderTop(BorderStyle.THIN);
        currencyStyle.setBorderRight(BorderStyle.THIN);
        currencyStyle.setBorderLeft(BorderStyle.THIN);

        CellStyle dateStyle = workbook.createCellStyle();
        dateStyle.setDataFormat(df.getFormat("dd/MM/yyyy HH:mm:ss"));
        dateStyle.setBorderBottom(BorderStyle.THIN);
        dateStyle.setBorderTop(BorderStyle.THIN);
        dateStyle.setBorderRight(BorderStyle.THIN);
        dateStyle.setBorderLeft(BorderStyle.THIN);

        int rowCount = 1;
        for (OrderDeleteHistoryEntity item : listHistory) {
            Row row = sheet.createRow(rowCount++);
            Cell c0 = row.createCell(0);
            c0.setCellValue(rowCount - 1);
            c0.setCellStyle(normalBorder);
            Cell c1 = row.createCell(1);
            c1.setCellValue(item.getOrderId());
            c1.setCellStyle(normalBorder);
            Cell c2 = row.createCell(2);
            c2.setCellValue(item.getProductName());
            c2.setCellStyle(normalBorder);
            Cell c3 = row.createCell(3);
            c3.setCellValue(item.getAmount() != null ? item.getAmount() : 0);
            c3.setCellStyle(normalBorder);
            Cell c4 = row.createCell(4);
            c4.setCellValue(item.getPrice() != null ? item.getPrice() : 0);
            c4.setCellStyle(currencyStyle);
            Cell c5 = row.createCell(5);
            c5.setCellValue(item.getDiscount() != null ? item.getDiscount() : 0);
            c5.setCellStyle(currencyStyle);
            Cell c6 = row.createCell(6);
            c6.setCellValue(item.getDimensions() != null ? item.getDimensions() : "");
            c6.setCellStyle(normalBorder);
            Cell c7 = row.createCell(7);
            c7.setCellValue(item.getColor() != null ? item.getColor() : "");
            c7.setCellStyle(normalBorder);
            Cell c8 = row.createCell(8);
            c8.setCellValue(item.getMaterial() != null ? item.getMaterial() : "");
            c8.setCellStyle(normalBorder);
            Cell c9 = row.createCell(9);
            c9.setCellValue(item.getCustomerName());
            c9.setCellStyle(normalBorder);
            Cell c10 = row.createCell(10);
            c10.setCellValue(item.getPhone());
            c10.setCellStyle(normalBorder);
            Cell c11 = row.createCell(11);
            c11.setCellValue(item.getStatusName());
            c11.setCellStyle(normalBorder);

            Cell c12 = row.createCell(12);
            if (item.getOrderCreatedDate() != null) {
                c12.setCellValue(item.getOrderCreatedDate());
                c12.setCellStyle(dateStyle);
            } else {
                c12.setCellStyle(normalBorder);
            }
            Cell c13 = row.createCell(13);
            if (item.getOrderUpdatedDate() != null) {
                c13.setCellValue(item.getOrderUpdatedDate());
                c13.setCellStyle(dateStyle);
            } else {
                c13.setCellStyle(normalBorder);
            }
            Cell c14 = row.createCell(14);
            if (item.getDeletedDate() != null) {
                c14.setCellValue(item.getDeletedDate());
                c14.setCellStyle(dateStyle);
            } else {
                c14.setCellStyle(normalBorder);
            }
        }

        for (int i = 0; i < headers.length; i++) {
            sheet.autoSizeColumn(i);
        }

        workbook.write(response.getOutputStream());
        workbook.close();
    }

    @PostMapping("/admin/update-item/{id}")
    @Transactional
    @SuppressWarnings("unchecked")
    public ResponseEntity<?> updateOrderDetail(@PathVariable Long id, @RequestBody Map<String, Object> payload) {
        try {
            OderDetailEntity item = orderDetailRepo.findById(id)
                    .orElseThrow(() -> new RuntimeException("Không tìm thấy chi tiết sản phẩm"));

            if (payload.containsKey("amount"))
                item.setAmount(Long.valueOf(payload.get("amount").toString()));

            boolean productChanged = false;
            if (payload.get("product") != null) {
                Map<String, Object> prodMap = (Map<String, Object>) payload.get("product");
                Long productId = Long.valueOf(prodMap.get("id").toString());
                ProductEntity product = productRepo.findById(productId)
                        .orElseThrow(() -> new RuntimeException("Không tìm thấy sản phẩm"));
                productChanged = item.getProduct() == null || !productId.equals(item.getProduct().getId());
                item.setProduct(product);
                if (productChanged) {
                    item.setPrice(getDiscountedProductPrice(product));
                }
            }

            if (!productChanged && payload.containsKey("price")) {
                item.setPrice(Long.valueOf(payload.get("price").toString()));
            }

            if (payload.containsKey("color")) {
                if (payload.get("color") == null) {
                    item.setColor(null);
                } else {
                    Map<String, Object> colorMap = (Map<String, Object>) payload.get("color");
                    colorRepo.findById(Long.valueOf(colorMap.get("id").toString())).ifPresent(item::setColor);
                }
            }

            if (payload.containsKey("material")) {
                if (payload.get("material") == null) {
                    item.setMaterial(null);
                } else {
                    Map<String, Object> matMap = (Map<String, Object>) payload.get("material");
                    materialRepo.findById(Long.valueOf(matMap.get("id").toString())).ifPresent(item::setMaterial);
                }
            }

            if (payload.containsKey("dimensions")) {
                if (payload.get("dimensions") == null) {
                    item.setDimensions(null);
                } else {
                    Map<String, Object> dimMap = (Map<String, Object>) payload.get("dimensions");
                    dimensionsRepo.findById(Long.valueOf(dimMap.get("id").toString())).ifPresent(item::setDimensions);
                }
            }

            orderDetailRepo.save(item);

            OderEntity orderItem = item.getOrder();
            if (orderItem != null) {
                orderItem.setUpdatedDate(new java.util.Date());
                orderRepo.save(orderItem);
            }

            recalculateBillForOrder(item.getOrder().getId());

            return ResponseEntity.ok("Cập nhật sản phẩm trong đơn hàng thành công");
        } catch (Exception e) {
            return ResponseEntity.status(500).body("Lỗi: " + e.getMessage());
        }
    }

    @GetMapping("/admin/all")
    public PageResponse<OderEntity> getAllAdmin(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String search) {
        return PageResponse.of(orderRepo.findWithSearch(search,
                PageRequest.of(page, size, Sort.by("id").descending())));
    }

    @GetMapping("/admin/detail/{orderId}")
    public List<OderDetailEntity> getOrderItems(@PathVariable Long orderId) {
        return orderDetailRepo.findByOrderId(orderId);
    }

    @GetMapping("/export-excel")
    public void exportToExcel(HttpServletResponse response) throws IOException {
        response.setContentType("application/octet-stream");
        String headerKey = "Content-Disposition";
        String headerValue = "attachment; filename=orders_detail.xlsx";
        response.setHeader(headerKey, headerValue);

        List<OderEntity> listOrders = orderRepo.findAll();

        Workbook workbook = new XSSFWorkbook();
        Sheet sheet = workbook.createSheet("Order Details");

        CellStyle headerStyle = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        headerStyle.setFont(font);
        headerStyle.setAlignment(HorizontalAlignment.CENTER);
        headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        headerStyle.setBorderBottom(BorderStyle.THIN);
        headerStyle.setBorderTop(BorderStyle.THIN);
        headerStyle.setBorderRight(BorderStyle.THIN);
        headerStyle.setBorderLeft(BorderStyle.THIN);

        Row headerRow = sheet.createRow(0);
        String[] headers = {
                "ID Đơn", "Khách hàng", "SĐT", "Địa chỉ",
                "Người nhận khác", "SĐT Người nhận",
                "Sản phẩm & Thuộc tính", "Số lượng", "Đơn giá", "Thành tiền",
                "Giảm giá (Đơn)", "Tổng thanh toán",
                "Thanh toán", "Vận chuyển", "Ngày tạo", "Ngày sửa"
        };
        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }

        CellStyle currencyStyle = workbook.createCellStyle();
        DataFormat df = workbook.createDataFormat();
        currencyStyle.setDataFormat(df.getFormat("#,##0"));
        currencyStyle.setBorderBottom(BorderStyle.THIN);
        currencyStyle.setBorderTop(BorderStyle.THIN);
        currencyStyle.setBorderRight(BorderStyle.THIN);
        currencyStyle.setBorderLeft(BorderStyle.THIN);

        CellStyle dateStyle = workbook.createCellStyle();
        dateStyle.setDataFormat(df.getFormat("dd/MM/yyyy HH:mm:ss"));
        dateStyle.setBorderBottom(BorderStyle.THIN);
        dateStyle.setBorderTop(BorderStyle.THIN);
        dateStyle.setBorderRight(BorderStyle.THIN);
        dateStyle.setBorderLeft(BorderStyle.THIN);

        CellStyle normalBorder = workbook.createCellStyle();
        normalBorder.setBorderBottom(BorderStyle.THIN);
        normalBorder.setBorderTop(BorderStyle.THIN);
        normalBorder.setBorderRight(BorderStyle.THIN);
        normalBorder.setBorderLeft(BorderStyle.THIN);

        int rowCount = 1;
        for (OderEntity order : listOrders) {
            List<OderDetailEntity> items = orderDetailRepo.findByOrderId(order.getId());
            List<BillEntity> bills = billRepo.findByOrderbill_Id(order.getId());
            long orderDiscount = 0;
            long orderFinalTotal = 0;
            if (!bills.isEmpty()) {
                orderDiscount = bills.get(0).getDiscount() != null ? bills.get(0).getDiscount() : 0;
                orderFinalTotal = bills.get(0).getTotalMoneyaftersaleoff() != null
                        ? bills.get(0).getTotalMoneyaftersaleoff()
                        : 0;
            }

            for (OderDetailEntity item : items) {
                Row row = sheet.createRow(rowCount++);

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
                c4.setCellValue(order.getReceiverName() != null ? order.getReceiverName() : "");
                c4.setCellStyle(normalBorder);
                Cell c5 = row.createCell(5);
                c5.setCellValue(order.getReceiverPhone() != null ? order.getReceiverPhone() : "");
                c5.setCellStyle(normalBorder);

                String name = (item.getProduct() != null) ? item.getProduct().getName() : "Sản phẩm đã bị xóa";
                StringBuilder prodInfo = new StringBuilder(name);
                if (item.getColor() != null || item.getMaterial() != null || item.getDimensions() != null) {
                    prodInfo.append(" (");
                    boolean first = true;
                    if (item.getColor() != null) {
                        prodInfo.append("Màu: ").append(item.getColor().getNameColor());
                        first = false;
                    }
                    if (item.getMaterial() != null) {
                        if (!first)
                            prodInfo.append(", ");
                        prodInfo.append("Chất liệu: ").append(item.getMaterial().getNameMaterial());
                        first = false;
                    }
                    if (item.getDimensions() != null) {
                        if (!first)
                            prodInfo.append(", ");
                        prodInfo.append("Kích cỡ: ").append(item.getDimensions().getNameD());
                    }
                    prodInfo.append(")");
                }
                Cell c6 = row.createCell(6);
                c6.setCellValue(prodInfo.toString());
                c6.setCellStyle(normalBorder);
                Cell c7 = row.createCell(7);
                c7.setCellValue(item.getAmount());
                c7.setCellStyle(normalBorder);
                Cell c8 = row.createCell(8);
                c8.setCellValue(item.getPrice());
                c8.setCellStyle(currencyStyle);
                Cell c9 = row.createCell(9);
                c9.setCellValue(item.getAmount() * item.getPrice());
                c9.setCellStyle(currencyStyle);
                Cell c10 = row.createCell(10);
                c10.setCellValue(orderDiscount);
                c10.setCellStyle(currencyStyle);
                Cell c11 = row.createCell(11);
                c11.setCellValue(orderFinalTotal);
                c11.setCellStyle(currencyStyle);
                Cell c12 = row.createCell(12);
                c12.setCellValue(order.getMethodofPayment() != null ? order.getMethodofPayment().getName_mop() : "N/A");
                c12.setCellStyle(normalBorder);
                Cell c13 = row.createCell(13);
                c13.setCellValue(order.getShipMethod() != null ? order.getShipMethod().getNameSM() : "N/A");
                c13.setCellStyle(normalBorder);

                Cell c14 = row.createCell(14);
                if (order.getCreatedDate() != null) {
                    c14.setCellValue(order.getCreatedDate());
                    c14.setCellStyle(dateStyle);
                } else {
                    c14.setCellStyle(normalBorder);
                }
                Cell c15 = row.createCell(15);
                if (order.getUpdatedDate() != null) {
                    c15.setCellValue(order.getUpdatedDate());
                    c15.setCellStyle(dateStyle);
                } else {
                    c15.setCellStyle(normalBorder);
                }
            }
        }

        for (int i = 0; i < headers.length; i++) {
            sheet.autoSizeColumn(i);
        }

        workbook.write(response.getOutputStream());
        workbook.close();
    }
}
