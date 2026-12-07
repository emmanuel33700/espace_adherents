package fr.espaceadh.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.security.access.expression.method.MethodSecurityExpressionHandler;
import org.springframework.security.config.annotation.method.configuration.GlobalMethodSecurityConfiguration;

public abstract class MethodSecurityConfig extends GlobalMethodSecurityConfiguration {

    @Autowired
    private ApplicationContext applicationContext;

    @Override
    protected MethodSecurityExpressionHandler createExpressionHandler() {
        CustomMethodSecurityExpressionHandler handler = newExpressionHandler();
        handler.setApplicationContext(applicationContext);
        handler.setPermissionEvaluator(new CustomPermissionEvaluator());
        return handler;
    }

    protected CustomMethodSecurityExpressionHandler newExpressionHandler() {
        return new CustomMethodSecurityExpressionHandler();
    }
}
