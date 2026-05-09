package com.flrhub.controller;

import com.flrhub.service.EmailService;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class PageController {
    private static final Logger LOGGER = LoggerFactory.getLogger(PageController.class);

    private final JdbcTemplate jdbcTemplate;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    public PageController(JdbcTemplate jdbcTemplate, PasswordEncoder passwordEncoder, EmailService emailService) {
        this.jdbcTemplate = jdbcTemplate;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    @GetMapping("/")
    public String home(Model model) {
        List<CategoryCard> categories = jdbcTemplate.query(
            """
            SELECT name, slug
            FROM categories
            WHERE `order` IS NOT NULL
            ORDER BY `order` ASC
            LIMIT 10
            """,
            (rs, rowNum) -> new CategoryCard(
                rs.getString("name"),
                rs.getString("slug"),
                rowNum
            )
        );

        model.addAttribute("categories", categories);
        model.addAttribute("gridStructure", List.of(
            List.of(0, 3, 5),
            List.of(1, 4, 6),
            List.of(2, 7, 8, 9, -1)
        ));
        return "home";
    }

    @GetMapping("/b2b")
    public String b2bEntry() {
        return "redirect:/b2b/login";
    }

    @GetMapping("/b2b/login")
    public String b2bLogin() {
        return "b2b-login";
    }

    @GetMapping("/b2b/register")
    public String b2bRegister() {
        return "b2b-register";
    }

    @PostMapping("/b2b/register")
    public String registerB2bUser(
        @RequestParam String firstName,
        @RequestParam String lastName,
        @RequestParam String email,
        @RequestParam String password,
        @RequestParam(defaultValue = "Builder") String type,
        RedirectAttributes redirectAttributes
    ) {
        if (!List.of("Builder", "Installer").contains(type)) {
            redirectAttributes.addFlashAttribute("error", "Please choose a valid account type.");
            return "redirect:/b2b/register";
        }

        if (password == null || password.length() < 8) {
            redirectAttributes.addFlashAttribute("error", "Password must be at least 8 characters.");
            return "redirect:/b2b/register";
        }

        Integer existingUsers = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM users WHERE email = ?",
            Integer.class,
            email
        );

        if (existingUsers != null && existingUsers > 0) {
            redirectAttributes.addFlashAttribute("error", "An account with this email already exists.");
            return "redirect:/b2b/register";
        }

        jdbcTemplate.update(
            """
            INSERT INTO users
                (first_name, last_name, email, uid, password, type, status, email_verified_at, created_at, updated_at)
            VALUES
                (?, ?, ?, ?, ?, ?, 'Activated', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
            """,
            firstName.trim(),
            lastName.trim(),
            email.trim().toLowerCase(),
            UUID.randomUUID().toString(),
            passwordEncoder.encode(password),
            type
        );

        try {
            emailService.sendB2bRegistrationEmail(email.trim().toLowerCase(), firstName.trim());
        } catch (RuntimeException exception) {
            LOGGER.warn("B2B registration email failed for {}", email, exception);
        }

        redirectAttributes.addFlashAttribute("registered", true);
        return "redirect:/b2b/login";
    }

    @GetMapping("/b2b/dashboard")
    public String b2bDashboard(Model model) {
        model.addAttribute("cards", List.of(
            new DashboardCard("Projects", "Manage your project files all in one convenient place", "/b2b/projects", "projects-icon.svg", false),
            new DashboardCard("Marketplace", "Access Australia's leading flooring marketplace", "/b2b/marketplace", "marketplace-icon.svg", false),
            new DashboardCard("Job Board", "Connect with qualified installers by posting a job on our job board", "/b2b/job-board", "jobs-icon.svg", false),
            new DashboardCard("FLRHUB Orders", "Track and manage your orders", "/b2b/orders", "orders-icon.svg", false),
            new DashboardCard("Invoicing", "Create and manage customer invoices", "/b2b/invoices", "invoicing-icon.svg", false),
            new DashboardCard("Quotes", "Create and manage customer quotes", "/b2b/customerquotes", "customerquote.svg", false),
            new DashboardCard("Costing Sheets", "Create and manage costing sheets", "/b2b/costing-sheet", "costingsheet.svg", false),
            new DashboardCard("Calendar", "Manage your flooring deliveries and meetings on your calendar", "/b2b/calendar", "calendar-icon.svg", false),
            new DashboardCard("Notifications", "Stay updated with important alerts and updates", "/b2b/notifications", "notifications-icon.svg", false),
            new DashboardCard("Contacts", "Manage your customer and supplier contacts", "/b2b/contact", "contacts-icon.svg", false),
            new DashboardCard("Settings", "Personalise and manage account settings", "/b2b/settings", "setting.svg", false),
            new DashboardCard("Community", "Connect with other flooring professionals", null, "community-icon.svg", true),
            new DashboardCard("Contact Us", "Get in touch with our customer service team", "https://flrhub.com.au/#contact", "contacts-icon.svg", false)
        ));
        return "b2b-dashboard";
    }

    public record CategoryCard(String name, String slug, int imageIndex) {
    }

    public record DashboardCard(String title, String description, String href, String icon, boolean comingSoon) {
    }
}
