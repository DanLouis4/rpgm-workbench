package com.danlouis.ttrpgmanager.security;

import java.io.IOException;
import java.util.HashSet;
import java.util.stream.Collectors;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Enforces account suspension and refreshes changed functional authorities.
 *
 * @author Daniel Louis
 */
public class AccountStatusFilter extends OncePerRequestFilter {
    private final UserDetailsService userDetailsService;

    /**
     * Constructs an AccountStatusFilter instance with the supplied dependencies.
     *
     * @param userDetailsService service used for user details operations
     */
    public AccountStatusFilter(UserDetailsService userDetailsService) {
        this.userDetailsService = userDetailsService;
    }

    /**
     * Checks the current account on authenticated requests. Refreshes changed functional
     * authorities and invalidates sessions for disabled or missing accounts or changes in
     * administrative authority.
     *
     * @param request current HTTP request
     * @param response current HTTP response
     * @param chain remaining servlet filter chain
     * @throws ServletException if servlet processing fails
     * @throws IOException if an I/O operation fails
     */
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            boolean valid;
            try {
                var user = userDetailsService.loadUserByUsername(authentication.getName());
                valid = user.isEnabled();
                var currentRoles = authentication.getAuthorities().stream()
                        .filter(authority -> authority.getAuthority().startsWith("ROLE_"))
                        .collect(Collectors.toSet());
                var databaseRoles = new HashSet<>(user.getAuthorities());
                // Administrative grants or revocations require fresh authentication.
                boolean wasAdmin = currentRoles.stream().anyMatch(a -> "ROLE_ADMINISTRATOR".equals(a.getAuthority()));
                boolean isAdmin = databaseRoles.stream().anyMatch(a -> "ROLE_ADMINISTRATOR".equals(a.getAuthority()));
                if (wasAdmin != isAdmin) {
                    valid = false;
                }
                if (valid && !databaseRoles.equals(currentRoles)) {
                    var updatedAuthorities = new java.util.ArrayList<org.springframework.security.core.GrantedAuthority>(user.getAuthorities());
                    authentication.getAuthorities().stream()
                            .filter(a -> !a.getAuthority().startsWith("ROLE_"))
                            .forEach(updatedAuthorities::add);
                    // Refresh authorities from the database without retaining a password hash in the session.
                    var principal = org.springframework.security.core.userdetails.User.withUsername(user.getUsername())
                            .password("").authorities(updatedAuthorities).build();
                    var refreshed = UsernamePasswordAuthenticationToken.authenticated(principal, null, updatedAuthorities);
                    refreshed.setDetails(authentication.getDetails());
                    SecurityContext context = SecurityContextHolder.createEmptyContext();
                    context.setAuthentication(refreshed);
                    SecurityContextHolder.setContext(context);
                    new HttpSessionSecurityContextRepository().saveContext(context, request, response);
                }
            } catch (UsernameNotFoundException ex) {
                valid = false;
            }
            if (!valid) {
                new SecurityContextLogoutHandler().logout(request, response, authentication);
                response.sendRedirect(request.getContextPath() + "/login");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
