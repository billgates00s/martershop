package com.sportshop.scheduler;

import com.sportshop.service.DashboardReportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class DashboardReportScheduler {

    @Autowired
    private DashboardReportService reportService;

    /**
     * Tự động gửi báo cáo dashboard vào lúc 19:30 hằng ngày.
     * Cron format: "second minute hour day-of-month month day-of-week"
     */
    @Scheduled(cron = "0 05 20 * * *")
    public void scheduleDailyReport() {
        try {
            System.out.println("Starting scheduled dashboard report at: " + LocalDateTime.now());
            int sentAdmins = reportService.sendReport();
            System.out.println("Finished scheduled dashboard report. Sent to " + sentAdmins + " admins.");
        } catch (Exception e) {
            System.err.println("Error in scheduled dashboard report:");
            e.printStackTrace();
        }
    }
}
