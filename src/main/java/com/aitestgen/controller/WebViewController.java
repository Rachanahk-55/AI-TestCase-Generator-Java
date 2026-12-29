package com.aitestgen.controller;

import com.aitestgen.client.GeminiClient;
import com.aitestgen.model.TestType;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Serves the Thymeleaf + Bootstrap 5 web interface at {@code /}.
 */
@Controller
public class WebViewController {

    private final GeminiClient geminiClient;

    public WebViewController(GeminiClient geminiClient) {
        this.geminiClient = geminiClient;
    }

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("allTestTypes", TestType.values());
        model.addAttribute("geminiConfigured", geminiClient.isConfigured());
        model.addAttribute("geminiModel", geminiClient.getModelName());
        return "index";
    }
}
