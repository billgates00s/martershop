package com.sportshop.controller;

import com.sportshop.dto.DashboardStatsDTO;
import com.sportshop.service.DashboardService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.sportshop.service.DashboardReportService;
import com.sportshop.repository.UserRepository;

@CrossOrigin
@RestController
@RequestMapping("/dashboard")
public class DashboardController {

    @Autowired
    private DashboardService dashboardService;

    @Autowired
    private DashboardReportService reportService;

    @Autowired
    private UserRepository userRepo;

    @GetMapping("/stats")
    public ResponseEntity<DashboardStatsDTO> getStats() {
        return ResponseEntity.ok(dashboardService.getStats());
    }

    @PostMapping("/send-report")
    public ResponseEntity<String> sendReport() {
        try {
            int sentAdmins = reportService.sendReport();
            if (sentAdmins > 0) {
                return ResponseEntity.ok("Thành công - đã gửi đến " + sentAdmins + " email (có đính kèm PDF & Excel)");
            } else {
                return ResponseEntity.ok("Không tìm thấy admin nào để gửi báo cáo.");
            }
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500).body("Lỗi khi gửi báo cáo: " + e.getMessage());
        }
    }

    @GetMapping("/report-info")
    public ResponseEntity<java.util.Map<String, Object>> getReportInfo() {
        java.util.List<com.sportshop.entity.UserEntity> admins = userRepo.findAdmins();
        java.util.List<String> emails = admins.stream()
                .map(u -> u.getEmail())
                .filter(e -> e != null && !e.isBlank())
                .toList();
        java.util.Map<String, Object> info = new java.util.HashMap<>();
        info.put("schedule", "Mỗi ngày lúc 19:30 PM (GMT+7)");
        info.put("recipients", emails);
        return ResponseEntity.ok(info);
    }
}
