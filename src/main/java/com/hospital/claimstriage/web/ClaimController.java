package com.hospital.claimstriage.web;

import com.hospital.claimstriage.ClaimService;
import com.hospital.claimstriage.ClaimService.ClaimResult;
import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class ClaimController {

    private final ClaimService service;
    private final Map<String, ClaimResult> results = new ConcurrentHashMap<>();

    public ClaimController(ClaimService service) {
        this.service = service;
    }

    @GetMapping("/")
    public String show(Model model) throws IOException {
        model.addAttribute("rows", service.claimNames().stream()
                .map(name -> new Row(name, results.get(name))).toList());
        return "claims";
    }

    @PostMapping("/process")
    public String process(@RequestParam("name") String name) throws IOException {
        results.put(name, service.process(name));
        return "redirect:/";
    }

    public record Row(String name, ClaimResult result) {
    }
}
