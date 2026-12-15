package com.codenotfound.endpoint;

import java.math.BigInteger;

import jakarta.jws.WebService;

import org.apache.cxf.feature.Features;
import org.example.ticketagent.TFlightsResponse;
import org.example.ticketagent.TListFlights;
import org.example.ticketagent.TListFlightsHeader;
import org.example.ticketagent_wsdl11.TicketAgent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@WebService(endpointInterface = "org.example.ticketagent_wsdl11.TicketAgent",
    targetNamespace = "http://example.org/TicketAgent.wsdl11",
    serviceName = "TicketAgentService", portName = "TicketAgentPort",
    wsdlLocation = "classpath:wsdl/ticketagent.wsdl")
// logs the SOAP messages that the endpoint receives and sends
@Features(features = "org.apache.cxf.ext.logging.LoggingFeature")
public class TicketAgentImpl implements TicketAgent {

  private static final Logger LOGGER = LoggerFactory.getLogger(TicketAgentImpl.class);

  @Override
  public TFlightsResponse listFlights(TListFlightsHeader header, TListFlights body) {
    LOGGER.info("Endpoint received clientId='{}'", header.getClientId());

    TFlightsResponse response = new TFlightsResponse();
    response.getFlightNumber().add(BigInteger.valueOf(101));

    // our preferred client gets an extra flight
    if ("abc123".equals(header.getClientId())) {
      response.getFlightNumber().add(BigInteger.valueOf(202));
    }

    return response;
  }
}
