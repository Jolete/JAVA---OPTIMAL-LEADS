package com.optimalleads.core.application;

import com.optimalleads.core.application.port.OutboxOperations;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class OutboxService {
    private final OutboxOperations operations;

    public OutboxService(OutboxOperations operations) {
        this.operations = operations;
    }

    public List<String> pending() {
        return operations.pending();
    }

    public int flush() {
        return operations.flush();
    }
}
