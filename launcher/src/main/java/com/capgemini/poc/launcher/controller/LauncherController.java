package com.capgemini.poc.launcher.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class LauncherController {

    @GetMapping("/")
    public String home(Model model) {
        model.addAttribute("authServerUrl", "http://localhost:8080");
        model.addAttribute("defaultClientUrl", "http://localhost:9090");
        model.addAttribute("advancedClientUrl", "http://localhost:9091");
        return "index";
    }
}
