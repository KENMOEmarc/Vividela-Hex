package ken.vivid;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class VividelaApplication {
    public static void main(String[] args) {
        SpringApplication.run(VividelaApplication.class, args);
    }
}
