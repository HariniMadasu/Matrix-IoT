
package com.matrixiot.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.matrixiot.dto.NetworkConnectionDTO;
import com.matrixiot.service.NetworkCommunicationQueryService;

@RestController
@RequestMapping("/api/network-communications")
public class NetworkCommunicationController {

    private final NetworkCommunicationQueryService queryService;

    public NetworkCommunicationController(
            NetworkCommunicationQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping("/device/{deviceId}")
    public ResponseEntity<List<NetworkConnectionDTO>> getDeviceConnections(
            @PathVariable Long deviceId) {

        return ResponseEntity.ok(
                queryService.getConnectionsForDevice(deviceId)
        );
    }
}
