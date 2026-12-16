package com.codenotfound.client;

import org.apache.cxf.jaxws.JaxWsProxyFactoryBean;
import org.example.ticketagent_wsdl11.TicketAgent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ssl.SslBundle;
import org.springframework.boot.ssl.SslBundles;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.codenotfound.security.SignatureInterceptors;

@Configuration
public class ClientConfig {

  @Bean
  public TicketAgent ticketAgentProxy(SslBundles sslBundles,
      @Value("${app.ticketagent.address}") String address) {
    SslBundle sslBundle = sslBundles.getBundle("client");

    JaxWsProxyFactoryBean jaxWsProxyFactoryBean = new JaxWsProxyFactoryBean();
    jaxWsProxyFactoryBean.setServiceClass(TicketAgent.class);
    jaxWsProxyFactoryBean.setAddress(address);
    // sign the requests
    jaxWsProxyFactoryBean.getOutInterceptors().add(SignatureInterceptors.signing(sslBundle));
    // check the signature of the responses
    jaxWsProxyFactoryBean.getInInterceptors().add(SignatureInterceptors.verifying(sslBundle));

    return jaxWsProxyFactoryBean.create(TicketAgent.class);
  }
}
