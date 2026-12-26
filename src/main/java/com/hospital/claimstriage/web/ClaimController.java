package com.hospital.claimstriage.web;

import com.hospital.claimstriage.ClaimService;
import com.hospital.claimstriage.ClaimService.ClaimResult;
import com.hospital.claimstriage.review.AuditLog;
import com.hospital.claimstriage.review.HumanReview;
import com.hospital.claimstriage.review.ReviewService;
import com.hospital.claimstriage.rules.Decision;
import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ClaimController {

    private final ClaimService service;
    private final ReviewService reviewService;
    private final AuditLog audit;
    private final Map<String, ClaimResult> results = new ConcurrentHashMap<>();
    private final Map<String, HumanReview> reviews = new ConcurrentHashMap<>();

    public ClaimController(ClaimService service, ReviewService reviewService, AuditLog audit) {
        this.service = service;
        this.reviewService = reviewService;
        this.audit = audit;
    }

    @GetMapping("/")
    public String show(Model model) throws IOException {
        model.addAttribute("rows", service.claimNames().stream()
                .map(name -> new Row(name, results.get(name), reviews.get(name))).toList());
        return "claims";
    }

    @PostMapping("/process")
    public String process(@RequestParam("name") String name) throws IOException {
        ClaimResult result = service.process(name);
        Decision d = result.decision();
        audit.write(d.claimId(), "SYSTEM", d.route().name(), d.payableAmount(), String.join("; ", d.reasons()), d.ruleVersion());
        results.put(name, result);
        reviews.remove(name);
        return "redirect:/";
    }

    @PostMapping("/review")
    public String review(@RequestParam("name") String name,
                         @RequestParam("action") HumanReview.Action action,
                         @RequestParam(name = "amount", required = false) BigDecimal amount,
                         @RequestParam("assessor") String assessor,
                         @RequestParam("reason") String reason,
                         RedirectAttributes page) {
        ClaimResult result = results.get(name);
        if (result == null || reviews.containsKey(name)) {
            page.addFlashAttribute("error", "This claim is not waiting for a review.");
            return "redirect:/";
        }
        try {
            reviews.put(name, reviewService.review(result.decision(), action, amount, assessor, reason));
        } catch (IllegalArgumentException e) {
            page.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/";
    }

    public record Row(String name, ClaimResult result, HumanReview review) {
    }
}
