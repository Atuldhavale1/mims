package app;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@SpringBootApplication
public class App {
    public static void main(String[] args) {
        SpringApplication.run(App.class, args);
    }

    @Bean
    UserDetailsService users(@Value("${app.password}") String pw) {
        var m = new InMemoryUserDetailsManager();
        for (String[] u : new String[][]{{"admin", "ADMIN"}, {"inventory", "INVENTORY"}, {"purchase", "PURCHASE"}, {"store", "STORE"}, {"viewer", "VIEWER"}})
            m.createUser(User.withUsername(u[0]).password("{noop}" + pw).roles(u[1]).build());
        return m;
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http) throws Exception {
        return http.csrf(c -> c.disable()).sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS)).authorizeHttpRequests(a -> a.requestMatchers("/", "/index.html", "/error").permitAll().requestMatchers(HttpMethod.GET, "/api/**").authenticated().requestMatchers("/api/stock").hasAnyRole("ADMIN", "INVENTORY", "STORE").requestMatchers("/api/materials/**", "/api/equipment/**").hasAnyRole("ADMIN", "INVENTORY").anyRequest().denyAll()).httpBasic(Customizer.withDefaults()).build();
    }
}
