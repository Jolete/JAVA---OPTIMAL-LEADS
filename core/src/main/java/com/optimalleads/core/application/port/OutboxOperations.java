package com.optimalleads.core.application.port;

import java.util.List;

public interface OutboxOperations {
    List<String> pending();

    int flush();
}
