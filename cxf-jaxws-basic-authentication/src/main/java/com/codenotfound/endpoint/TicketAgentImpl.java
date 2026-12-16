package com.codenotfound.endpoint;

import java.math.BigInteger;

import jakarta.jws.WebService;

import org.example.ticketagent.TFlightsResponse;
import org.example.ticketagent.TListFlights;
import org.example.ticketagent_wsdl11.TicketAgent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;

@WebService(endpointInterface = "org.example.ticketagent_wsdl11.TicketAgent",
    targetNamespace = "http://example.org/TicketAgent.wsdl11",
    serviceName = "TicketAgentService", portName = "TicketAgentPort",
    wsdlLocation = "classpath:wsdl/ticketagent.wsdl")
public class TicketAgentImpl implements TicketAgent {

  private static final Logger LOGGER = LoggerFactory.getLogger(TicketAgentImpl.class);

  @Override
  public TFlightsResponse listFlights(TListFlights body) {
    // Spring Security keeps the authenticated user in the SecurityContext
    LOGGER.info("Endpoint called by user={}",
        SecurityContextHolder.getContext().getAuthentication().getName());

    TFlightsResponse response = new TFlightsResponse();
    response.getFlightNumber().add(BigInteger.valueOf(101));

    return response;
  }
}
