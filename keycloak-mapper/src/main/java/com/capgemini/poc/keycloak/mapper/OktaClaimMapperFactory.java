package com.capgemini.poc.keycloak.mapper;

import org.keycloak.broker.provider.IdentityProviderMapper;
import com.google.auto.service.AutoService;

/**
 * Factory for OktaClaimMapper.
 * Uses AutoService for automatic SPI registration with Keycloak.
 */
@AutoService(IdentityProviderMapper.class)
public class OktaClaimMapperFactory extends OktaClaimMapper {
    // Factory inherits all implementation from OktaClaimMapper
    // The @AutoService annotation ensures it's automatically registered
}
