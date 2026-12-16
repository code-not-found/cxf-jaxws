package com.codenotfound.endpoint;

import org.apache.cxf.Bus;
import org.apache.cxf.jaxws.EndpointImpl;
import org.springframework.boot.ssl.SslBundle;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.codenotfound.security.SignatureInterceptors;

@Configuration
public class EndpointConfig {

  @Bean
  public EndpointImpl ticketAgentEndpoint(Bus bus, SslBundles sslBundles) {
    SslBundle sslBundle = sslBundles.getBundle("server");

    EndpointImpl endpoint = new EndpointImpl(bus, new TicketAgentImpl());
    // check the signature of the requests
    endpoint.getInInterceptors().add(SignatureInterceptors.verifying(sslBundle));
    // sign the responses
    endpoint.getOutInterceptors().add(SignatureInterceptors.signing(sslBundle));
    endpoint.publish("/ticketagent");

    return endpoint;
  }
}
