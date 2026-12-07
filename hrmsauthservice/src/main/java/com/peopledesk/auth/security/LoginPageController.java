package com.peopledesk.auth.security;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class LoginPageController {
    private final String signupUrl;

    public LoginPageController(@org.springframework.beans.factory.annotation.Value("${security.oidc.redirect-uri}") String redirect) {
        this.signupUrl = java.net.URI.create(redirect).resolve("/register").toString();
    }

    @GetMapping("/login")
    public String login(org.springframework.ui.Model model) {
        model.addAttribute("signupUrl", signupUrl);
        return "login";
    }
}
