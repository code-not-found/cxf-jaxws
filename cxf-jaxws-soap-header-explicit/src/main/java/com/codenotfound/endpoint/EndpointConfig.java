package com.codenotfound.endpoint;

import org.apache.cxf.Bus;
import org.apache.cxf.jaxws.EndpointImpl;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EndpointConfig {

  @Bean
  public EndpointImpl ticketAgentEndpoint(Bus bus) {
    EndpointImpl endpoint = new EndpointImpl(bus, new TicketAgentImpl());
    endpoint.publish("/ticketagent");

    return endpoint;
  }
}
