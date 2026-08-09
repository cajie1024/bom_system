package com.ringflow.web;

import java.io.IOException;
import java.util.Set;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.resource.PathResourceResolver;

@Configuration
class SpaResourceConfiguration implements WebMvcConfigurer {

    private static final Set<String> SERVER_PREFIXES = Set.of("api", "oauth", "actuator");

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/**")
                .addResourceLocations("classpath:/static/")
                .resourceChain(true)
                .addResolver(new SpaPathResourceResolver());
    }

    static boolean isSpaRoute(String resourcePath) {
        var normalized = resourcePath.startsWith("/") ? resourcePath.substring(1) : resourcePath;
        var firstSegment = normalized.contains("/")
                ? normalized.substring(0, normalized.indexOf('/'))
                : normalized;
        return !SERVER_PREFIXES.contains(firstSegment) && !normalized.contains(".");
    }

    private static final class SpaPathResourceResolver extends PathResourceResolver {

        @Override
        protected Resource getResource(String resourcePath, Resource location) throws IOException {
            if (!resourcePath.isBlank()) {
                var requested = location.createRelative(resourcePath);
                if (requested.exists() && requested.isReadable() && !isDirectory(requested)) {
                    return requested;
                }
            }
            if (!isSpaRoute(resourcePath)) {
                return null;
            }
            var index = location.createRelative("index.html");
            return index.exists() && index.isReadable() ? index : null;
        }

        private boolean isDirectory(Resource resource) throws IOException {
            return resource.isFile() && resource.getFile().isDirectory();
        }
    }
}
