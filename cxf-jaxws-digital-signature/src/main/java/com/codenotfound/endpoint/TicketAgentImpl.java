package com.codenotfound.endpoint;

import java.math.BigInteger;

import jakarta.jws.WebService;

import org.example.ticketagent.TFlightsResponse;
import org.example.ticketagent.TListFlights;
import org.example.ticketagent_wsdl11.TicketAgent;

@WebService(endpointInterface = "org.example.ticketagent_wsdl11.TicketAgent",
    targetNamespace = "http://example.org/TicketAgent.wsdl11",
    serviceName = "TicketAgentService", portName = "TicketAgentPort",
    wsdlLocation = "classpath:wsdl/ticketagent.wsdl")
public class TicketAgentImpl implements TicketAgent {

  @Override
  public TFlightsResponse listFlights(TListFlights body) {
    TFlightsResponse response = new TFlightsResponse();
    response.getFlightNumber().add(BigInteger.valueOf(101));

    return response;
  }
}
