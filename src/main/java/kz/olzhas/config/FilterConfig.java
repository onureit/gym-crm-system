package kz.olzhas.config;

import kz.olzhas.web.filter.RestCallLoggingFilter;
import kz.olzhas.web.filter.TransactionIdFilter;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;

/** Registers the logging filters; the transaction id must be set before the REST call is logged. */
@Configuration
public class FilterConfig {

    @Bean
    public FilterRegistrationBean<TransactionIdFilter> transactionIdFilter() {
        FilterRegistrationBean<TransactionIdFilter> registration =
                new FilterRegistrationBean<>(new TransactionIdFilter());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE);

        return registration;
    }

    @Bean
    public FilterRegistrationBean<RestCallLoggingFilter> restCallLoggingFilter() {
        FilterRegistrationBean<RestCallLoggingFilter> registration =
                new FilterRegistrationBean<>(new RestCallLoggingFilter());
        registration.setOrder(Ordered.HIGHEST_PRECEDENCE + 1);

        return registration;
    }
}
