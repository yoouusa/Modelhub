package cn.modelhub;

import org.apache.catalina.filters.HttpHeaderSecurityFilter;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.annotation.Bean;

@SpringBootApplication
public class ModelHub {
    public static void main(String[] args) {
        var context = (ServletWebServerApplicationContext) SpringApplication.run(ModelHub.class, args);
        int port = context.getWebServer().getPort();
        System.out.println("ModelHub http://127.0.0.1:" + port + "/");
    }

    @Bean
    HttpHeaderSecurityFilter responseHeaders() {
        return new HttpHeaderSecurityFilter();
    }
}
