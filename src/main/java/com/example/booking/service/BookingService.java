package com.example.booking.service;

import com.example.booking.processor.DynamicSchemaProcessor;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class BookingService {

    private final DynamicSchemaProcessor processor;

    public BookingService(DynamicSchemaProcessor processor) {
        this.processor = processor;
    }

    public Map<String, Object> processBooking(Map<String, Object> payload) {
        return processor.process(payload);
    }
}
