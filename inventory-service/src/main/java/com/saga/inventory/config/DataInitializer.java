package com.saga.inventory.config;

import com.saga.inventory.model.Product;
import com.saga.inventory.repository.ProductRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class DataInitializer implements CommandLineRunner {

    private final ProductRepository productRepository;

    public DataInitializer(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @Override
    public void run(String... args) {
        if (productRepository.count() == 0) {
            Product product1 = new Product();
            product1.setId(1L);
            product1.setName("Laptop");
            product1.setQuantity(10);
            product1.setPrice(BigDecimal.valueOf(999.99));
            productRepository.save(product1);

            Product product2 = new Product();
            product2.setId(2L);
            product2.setName("Mouse");
            product2.setQuantity(50);
            product2.setPrice(BigDecimal.valueOf(29.99));
            productRepository.save(product2);

            Product product3 = new Product();
            product3.setId(3L);
            product3.setName("Keyboard");
            product3.setQuantity(30);
            product3.setPrice(BigDecimal.valueOf(79.99));
            productRepository.save(product3);
        }
    }
}

