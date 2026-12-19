package fr.espaceadh.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class AccountPages {
    private final String front;

    public AccountPages(@Value("${web.app.base-url}") String base) {
        front = base.replaceAll("/+$", "") + "/";
    }

    @GetMapping("/login")
    String login(@RequestParam(defaultValue = "") String error, Model model) {
        model.addAttribute("reset", front + "auth/requestreset");
        switch (error) {
            case "email", "email-password" -> model.addAttribute("emailError", "Saisissez votre adresse e-mail.");
            case "format", "format-password" -> model.addAttribute("emailError", "Saisissez une adresse e-mail valide.");
            case "credentials" -> model.addAttribute("alert", "Adresse e-mail ou mot de passe incorrect.");
            case "service" -> model.addAttribute("alert",
                    "La connexion est momentanément indisponible. Veuillez réessayer plus tard.");
        }
        if (error.equals("password") || error.equals("email-password") || error.equals("format-password")) {
            model.addAttribute("passwordError", "Saisissez votre mot de passe.");
        }
        model.addAttribute("page", "login");
        return "account";
    }

    @GetMapping("/logout")
    String logout(Model model) {
        model.addAttribute("page", "logout");
        return "account";
    }

    @GetMapping("/signed-out")
    String signedOut(Model model) {
        model.addAttribute("page", "done");
        model.addAttribute("front", front);
        return "account";
    }
}
