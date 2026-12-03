package dev.sanadev.financas.report;

import dev.sanadev.financas.common.CurrentUser;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reports")
public class ReportController {
    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/monthly")
    public List<MonthlyReportResponse> monthly(Authentication authentication, @RequestParam String from,
                                               @RequestParam String to) {
        return reportService.monthly(CurrentUser.id(authentication), from, to);
    }
}
