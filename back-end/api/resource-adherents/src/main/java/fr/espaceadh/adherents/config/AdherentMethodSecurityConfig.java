package fr.espaceadh.adherents.config;

import fr.espaceadh.adherents.service.AdherentService;
import fr.espaceadh.security.CustomMethodSecurityExpressionHandler;
import fr.espaceadh.security.CustomMethodSecurityExpressionRoot;
import fr.espaceadh.security.MethodSecurityConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.Authentication;

@Configuration
@EnableMethodSecurity(proxyTargetClass = true, prePostEnabled = true, securedEnabled = true)
public class AdherentMethodSecurityConfig extends MethodSecurityConfig {

    @Autowired
    private ApplicationContext applicationContext;

    @Override
    protected CustomMethodSecurityExpressionHandler newExpressionHandler() {
        return new CustomMethodSecurityExpressionHandler() {
            @Override
            protected CustomMethodSecurityExpressionRoot createRoot(Authentication authentication) {
                return new AdherentMethodSecurityExpressionRoot(authentication, applicationContext.getBean(AdherentService.class));
            }
        };
    }
}
