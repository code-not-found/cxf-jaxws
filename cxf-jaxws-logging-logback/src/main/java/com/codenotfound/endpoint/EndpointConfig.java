package com.codenotfound.endpoint;

import org.apache.cxf.Bus;
import org.apache.cxf.ext.logging.LoggingFeature;
import org.apache.cxf.jaxws.EndpointImpl;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class EndpointConfig {

  @Bean
  public EndpointImpl ticketAgentEndpoint(Bus bus) {
    EndpointImpl endpoint = new EndpointImpl(bus, new TicketAgentImpl());
    // logs the requests that the endpoint receives, and the responses and faults that it sends
    endpoint.getFeatures().add(loggingFeature());
    endpoint.publish("/ticketagent");

    return endpoint;
  }

  private static LoggingFeature loggingFeature() {
    LoggingFeature loggingFeature = new LoggingFeature();
    // indents the XML of the SOAP messages
    loggingFeature.setPrettyLogging(true);

    return loggingFeature;
  }
}
