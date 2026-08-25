package com.i2i.wattie;

import org.apache.ignite.client.ClientCache;
import org.apache.ignite.client.IgniteClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = {
        "spring.sql.init.mode=never",
        "spring.autoconfigure.exclude=org.springframework.boot.jdbc.autoconfigure.DataSourceInitializationAutoConfiguration"
})
class WattieCoreApplicationTests {

    @MockitoBean
    private IgniteClient igniteClient;

    @MockitoBean
    private ClientCache clientCache;

    @BeforeEach
    void setUp() {
        when(igniteClient.getOrCreateCache(anyString())).thenReturn(clientCache);
    }

    @Test
    void contextLoads() {
    }

}
