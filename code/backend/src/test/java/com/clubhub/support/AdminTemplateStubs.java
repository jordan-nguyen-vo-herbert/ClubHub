package com.clubhub.support;

import java.util.Locale;
import java.util.Set;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import org.springframework.web.servlet.View;
import org.springframework.web.servlet.ViewResolver;

// Test-only stand-ins for the admin pages that FR-009.2 (#63) builds: templates/admin/clubs.html and admin/feedback.html.
// Until they exist, rendering those views fails, so a test of the back end would fail for a missing page instead of
// a broken controller. With @Import(AdminTemplateStubs.class) the test still checks the view name and the model,
// which is the contract in specs/features/roles-and-approval/design.md. Never part of the app itself.
@TestConfiguration
public class AdminTemplateStubs {
    private static final Set<String> ADMIN_VIEWS = Set.of("admin/clubs", "admin/feedback");

    @Bean
    public ViewResolver adminTemplateStubResolver() {
        return new StubResolver();
    }

    // Answers only for the two admin views, before Thymeleaf; every other view still renders its real template
    private static class StubResolver implements ViewResolver, Ordered {
        @Override
        public View resolveViewName(String viewName, Locale locale) {
            return ADMIN_VIEWS.contains(viewName) ? new EmptyHtmlView() : null;
        }

        @Override
        public int getOrder() {
            return Ordered.HIGHEST_PRECEDENCE + 10;
        }
    }

    // An empty HTML page, so the request completes with HTTP 200 and the model can be checked
    private static class EmptyHtmlView implements View {
        @Override
        public String getContentType() {
            return "text/html";
        }

        @Override
        public void render(java.util.Map<String, ?> model, jakarta.servlet.http.HttpServletRequest request,
                jakarta.servlet.http.HttpServletResponse response) {
            response.setContentType(getContentType());
        }
    }
}
