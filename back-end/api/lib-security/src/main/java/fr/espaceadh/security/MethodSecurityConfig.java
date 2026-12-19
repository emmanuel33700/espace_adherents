package fr.espaceadh.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.security.access.expression.method.MethodSecurityExpressionHandler;

public abstract class MethodSecurityConfig {

    @Autowired
    private ApplicationContext applicationContext;

    @org.springframework.context.annotation.Bean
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
