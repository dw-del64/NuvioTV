package com.nuvio.vpn.android;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class VpnDnsOverrideTest {
    @Test
    public void acceptsNumericIpv4AndIpv6AddressesOnly() {
        assertTrue(VpnDnsOverride.isValidAddress("1.1.1.1"));
        assertTrue(VpnDnsOverride.isValidAddress("2001:4860:4860::8888"));
        assertFalse(VpnDnsOverride.isValidAddress("dns.example.com"));
        assertFalse(VpnDnsOverride.isValidAddress("300.1.1.1"));
        assertFalse(VpnDnsOverride.isValidAddress("2001:::1"));
    }
}
