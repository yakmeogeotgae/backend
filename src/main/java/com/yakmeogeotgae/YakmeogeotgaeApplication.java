package com.yakmeogeotgae;

import java.util.TimeZone;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class YakmeogeotgaeApplication {

    // 서버의 시각은 KST다(ADR-0005). 빈이 만들어지기 전에 맞추고, main을 거치지 않는 테스트에도 적용되게 클래스 초기화에 둔다.
    static {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"));
    }

    public static void main(String[] args) {
        SpringApplication.run(YakmeogeotgaeApplication.class, args);
    }

}
