// Package of this file: com.northwind.taskmanager.security.
package com.northwind.taskmanager.security;

// Describes one parameter of a controller method (type, annotations).
import org.springframework.core.MethodParameter;
// Thrown when no authentication is available where one is required.
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
// Spring Security's "who is calling" interface.
import org.springframework.security.core.Authentication;
// Holds the Authentication of the request being processed (one per thread).
import org.springframework.security.core.context.SecurityContextHolder;
// The JWT-based Authentication implementation.
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
// The next three are part of the resolver method signature; we do not use them.
import org.springframework.web.bind.support.WebDataBinderFactory;
// Spring MVC: raw web request access.
import org.springframework.web.context.request.NativeWebRequest;
// Interface for "fill this controller parameter with a value".
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
// Spring MVC: view state passed to argument resolvers.
import org.springframework.web.method.support.ModelAndViewContainer;

/** Lets controller methods declare a {@link Caller} parameter instead of unpacking the JWT themselves. */
class CallerArgumentResolver implements HandlerMethodArgumentResolver {

    // Spring asks, for every controller parameter: "can you fill this one?" We answer yes only for Caller.
    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        // Gives back Caller.class.equals(parameter.getParameterType()).
        return Caller.class.equals(parameter.getParameterType());
    }

    // Spring then asks for the actual value; we build it from the current request's token.
    @Override
    // Builds the Caller from the authenticated token whenever a controller asks for one.
    public Caller resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
                                  NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
        // The security filters already stored the authenticated user for this request here.
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        // Only a JWT authentication can be turned into a Caller.
        if (authentication instanceof JwtAuthenticationToken token) {
            // Gives back Caller.from(token).
            return Caller.from(token);
        }
        // Should not happen because /api/** requires authentication; fail loudly rather than return null.
        throw new AuthenticationCredentialsNotFoundException("No bearer token authentication in the security context");
    }
}
