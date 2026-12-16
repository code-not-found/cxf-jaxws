package com.codenotfound.client;

import org.apache.cxf.configuration.jsse.TLSClientParameters;
import org.apache.cxf.frontend.ClientProxy;
import org.apache.cxf.jaxws.JaxWsProxyFactoryBean;
import org.apache.cxf.transport.http.HTTPConduit;
import org.example.ticketagent_wsdl11.TicketAgent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClientConfig {

  @Bean
  public TicketAgent ticketAgentProxy(SslBundles sslBundles,
      @Value("${app.ticketagent.address}") String address,
      @Value("${app.ticketagent.ssl-bundle}") String sslBundle) {
    JaxWsProxyFactoryBean jaxWsProxyFactoryBean = new JaxWsProxyFactoryBean();
    jaxWsProxyFactoryBean.setServiceClass(TicketAgent.class);
    jaxWsProxyFactoryBean.setAddress(address);
    TicketAgent ticketAgentProxy = jaxWsProxyFactoryBean.create(TicketAgent.class);

    // trust the certificates in the trust store of the SSL bundle
    TLSClientParameters tlsClientParameters = new TLSClientParameters();
    tlsClientParameters.setSslContext(sslBundles.getBundle(sslBundle).createSslContext());

    // the HTTP transport of the proxy uses these TLS settings for every connection
    HTTPConduit httpConduit = (HTTPConduit) ClientProxy.getClient(ticketAgentProxy).getConduit();
    httpConduit.setTlsClientParameters(tlsClientParameters);

    return ticketAgentProxy;
  }
}
