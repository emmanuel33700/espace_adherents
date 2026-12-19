package fr.espaceadh.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.StringJoiner;
import java.util.regex.Pattern;
import org.springframework.web.filter.OncePerRequestFilter;

final class LoginFieldsFilter extends OncePerRequestFilter {
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s.]+(?:\\.[^@\\s.]+)+");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        if ("POST".equals(request.getMethod()) && request.getRequestURI().equals(request.getContextPath() + "/login")) {
            String email = request.getParameter("username");
            String password = request.getParameter("password");
            var errors = new StringJoiner("-");
            if (email == null || email.isBlank()) {
                errors.add("email");
            } else if (!EMAIL.matcher(email.trim()).matches()) {
                errors.add("format");
            }
            if (password == null || password.isEmpty()) {
                errors.add("password");
            }
            if (errors.length() > 0) {
                response.sendRedirect(request.getContextPath() + "/login?error=" + errors);
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
