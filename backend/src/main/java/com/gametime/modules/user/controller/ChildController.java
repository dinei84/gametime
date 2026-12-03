package com.gametime.modules.user.controller;

import com.gametime.modules.auth.security.AuthenticatedUser;
import com.gametime.modules.user.dto.ChildResponse;
import com.gametime.modules.user.dto.CreateChildRequest;
import com.gametime.modules.user.service.ChildService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Gestão de filhos (US02). Exclusivo de {@code PARENT}.
 *
 * <p>A anotação está na classe, não nos métodos: assim um endpoint novo nasce protegido
 * e só fica aberto se alguém decidir abri-lo explicitamente.</p>
 */
@RestController
@RequestMapping("/children")
@PreAuthorize("hasRole('PARENT')")
public class ChildController {

    private final ChildService childService;

    public ChildController(ChildService childService) {
        this.childService = childService;
    }

    @PostMapping
    public ResponseEntity<ChildResponse> create(
            @AuthenticationPrincipal AuthenticatedUser parent,
            @Valid @RequestBody CreateChildRequest request) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(childService.create(parent, request));
    }

    @GetMapping
    public ResponseEntity<List<ChildResponse>> list(
            @AuthenticationPrincipal AuthenticatedUser parent) {

        return ResponseEntity.ok(childService.listChildren(parent));
    }
}
