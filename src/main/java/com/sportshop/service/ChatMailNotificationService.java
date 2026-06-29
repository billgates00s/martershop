package com.sportshop.service;

import com.sportshop.entity.UserEntity;
import com.sportshop.repository.UserRepository;
import jakarta.mail.internet.MimeMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Set;

@Service
public class ChatMailNotificationService {

    @Autowired
    private JavaMailSender mailSender;

    @Autowired
    private UserRepository userRepo;

    /**
     * Gửi email thông báo tin nhắn mới cho tất cả admin KHÔNG online.
     * 
     * @param onlineAdminIds Danh sách ID admin đang online trên Socket
     * @param senderName     Tên khách hàng gửi tin nhắn
     * @param messageContent Nội dung tin nhắn
     */
    @Async
    public void notifyOfflineAdmins(Set<String> onlineAdminIds, String senderName, String messageContent) {
        try {
            List<UserEntity> admins = userRepo.findAdmins();

            for (UserEntity admin : admins) {
                String email = admin.getEmail();
                if (email == null || email.isBlank()) continue;

                // Bỏ qua admin đang online (đã login vào admin page)
                String adminId = String.valueOf(admin.getId());
                if (onlineAdminIds.contains(adminId) || onlineAdminIds.contains("admin")) continue;

                // Tối ưu tốc độ bằng cách gửi song song (Parallel)
                java.util.concurrent.CompletableFuture.runAsync(() -> {
                    try {
                        MimeMessage mime = mailSender.createMimeMessage();
                        MimeMessageHelper helper = new MimeMessageHelper(mime, true, "UTF-8");
                        helper.setTo(email);
                        helper.setSubject("💬 Tin nhắn mới từ khách hàng: " + senderName);
                        helper.setText(buildHtmlEmail(senderName, messageContent, admin.getNameUser()), true);
                        
                        mailSender.send(mime);
                        System.out.println("[ChatMail] Đã gửi thông báo song song đến: " + email);
                    } catch (Exception e) {
                        System.err.println("[ChatMail] Lỗi gửi mail đến " + email + ": " + e.getMessage());
                    }
                });
            }
        } catch (Exception e) {
            System.err.println("[ChatMail] Lỗi tổng: " + e.getMessage());
        }
    }

    private String buildHtmlEmail(String senderName, String messageContent, String adminName) {
        return """
            <div style="font-family: 'Segoe UI', Arial, sans-serif; max-width: 560px; margin: 0 auto; background: #f8fafc; padding: 30px;">
                <div style="background: linear-gradient(135deg, #6366f1, #8b5cf6); padding: 24px; border-radius: 16px 16px 0 0; text-align: center;">
                    <h2 style="color: #fff; margin: 0; font-size: 20px;">💬 Tin nhắn mới từ Live Chat</h2>
                    <p style="color: rgba(255,255,255,0.85); margin: 6px 0 0; font-size: 13px;">Hệ thống CSKH - HC Shop</p>
                </div>
                <div style="background: #fff; padding: 28px; border-radius: 0 0 16px 16px; border: 1px solid #e2e8f0; border-top: none;">
                    <p style="color: #334155; font-size: 15px; margin: 0 0 16px;">
                        Xin chào <strong>%s</strong>,
                    </p>
                    <p style="color: #475569; font-size: 14px; margin: 0 0 20px;">
                        Bạn vừa nhận được tin nhắn mới từ khách hàng khi bạn đang offline:
                    </p>
                    <div style="background: #f1f5f9; border-left: 4px solid #6366f1; padding: 16px 20px; border-radius: 0 10px 10px 0; margin-bottom: 20px;">
                        <div style="font-size: 13px; color: #6366f1; font-weight: 600; margin-bottom: 6px;">
                            🧑 %s
                        </div>
                        <div style="font-size: 15px; color: #1e293b; line-height: 1.6;">
                            %s
                        </div>
                    </div>
                    <div style="text-align: center; margin: 24px 0 10px;">
                        <a href="http://localhost:5173/admin/customer-care" 
                           style="display: inline-block; background: linear-gradient(135deg, #6366f1, #4f46e5); color: white; padding: 12px 32px; border-radius: 10px; text-decoration: none; font-weight: 700; font-size: 14px; box-shadow: 0 4px 12px rgba(99,102,241,0.3);">
                            ↗️ Mở trang Chăm sóc khách hàng
                        </a>
                    </div>
                    <p style="color: #94a3b8; font-size: 12px; text-align: center; margin: 20px 0 0;">
                        Email này được gửi tự động khi bạn không online trên hệ thống Admin.
                    </p>
                </div>
            </div>
        """.formatted(
            adminName != null ? adminName : "Admin",
            senderName,
            messageContent
        );
    }
}
