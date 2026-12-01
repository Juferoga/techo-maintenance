package co.techo.maintenance.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration
public class TestDoubles {

    @Bean
    @Primary
    FakeLeaseDirectory fakeLeaseDirectory() {
        return new FakeLeaseDirectory();
    }

    @Bean
    @Primary
    FakeFileStorage fakeFileStorage() {
        return new FakeFileStorage();
    }

    @Bean
    @Primary
    RecordingEventPublisher recordingEventPublisher() {
        return new RecordingEventPublisher();
    }
}
