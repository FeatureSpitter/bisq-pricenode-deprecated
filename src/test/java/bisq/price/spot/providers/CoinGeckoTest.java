/*
 * This file is part of Bisq.
 *
 * Bisq is free software: you can redistribute it and/or modify it
 * under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or (at
 * your option) any later version.
 *
 * Bisq is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or
 * FITNESS FOR A PARTICULAR PURPOSE. See the GNU Affero General Public
 * License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with Bisq. If not, see <http://www.gnu.org/licenses/>.
 */

package bisq.price.spot.providers;

import bisq.price.spot.ExchangeRate;

import org.junit.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.junit.Assert.*;

public class CoinGeckoTest {

    private static final String PROVIDER = "COINGECKO";
    private static final long NOW = System.currentTimeMillis();

    @Test
    public void priceInversion_100000() {
        Map<String, Map<String, Double>> response = buildResponse("usdc", 100000.0);

        Set<ExchangeRate> rates = CoinGecko.convertToExchangeRates(response, NOW, PROVIDER);

        assertEquals(1, rates.size());
        ExchangeRate rate = rates.iterator().next();
        assertEquals("USDC", rate.getCurrency());
        assertEquals(0.00001, rate.getPrice(), 1e-12);
        assertEquals(PROVIDER, rate.getProvider());
    }

    @Test
    public void priceInversion_111359() {
        Map<String, Map<String, Double>> response = buildResponse("usdc", 111359.0);

        Set<ExchangeRate> rates = CoinGecko.convertToExchangeRates(response, NOW, PROVIDER);

        assertEquals(1, rates.size());
        ExchangeRate rate = rates.iterator().next();
        assertEquals("USDC", rate.getCurrency());
        assertEquals(1.0 / 111359.0, rate.getPrice(), 1e-15);
    }

    @Test
    public void zeroPriceIsFiltered() {
        Map<String, Map<String, Double>> response = buildResponse("usdc", 0.0);

        Set<ExchangeRate> rates = CoinGecko.convertToExchangeRates(response, NOW, PROVIDER);

        assertTrue(rates.isEmpty());
    }

    @Test
    public void negativePriceIsFiltered() {
        Map<String, Map<String, Double>> response = buildResponse("usdc", -50000.0);

        Set<ExchangeRate> rates = CoinGecko.convertToExchangeRates(response, NOW, PROVIDER);

        assertTrue(rates.isEmpty());
    }

    @Test
    public void nullResponseReturnsEmpty() {
        Set<ExchangeRate> rates = CoinGecko.convertToExchangeRates(null, NOW, PROVIDER);
        assertTrue(rates.isEmpty());
    }

    @Test
    public void missingBitcoinKeyReturnsEmpty() {
        Map<String, Map<String, Double>> response = new HashMap<>();
        response.put("ethereum", Collections.singletonMap("usdc", 3000.0));

        Set<ExchangeRate> rates = CoinGecko.convertToExchangeRates(response, NOW, PROVIDER);

        assertTrue(rates.isEmpty());
    }

    @Test
    public void unknownCoinGeckoIdIsIgnored() {
        Map<String, Map<String, Double>> response = buildResponse("xrp", 2.5);

        Set<ExchangeRate> rates = CoinGecko.convertToExchangeRates(response, NOW, PROVIDER);

        assertTrue(rates.isEmpty());
    }

    @Test
    public void nullPriceValueIsFiltered() {
        Map<String, Double> btcPrices = new HashMap<>();
        btcPrices.put("usdc", null);

        Map<String, Map<String, Double>> response = new HashMap<>();
        response.put("bitcoin", btcPrices);

        Set<ExchangeRate> rates = CoinGecko.convertToExchangeRates(response, NOW, PROVIDER);

        assertTrue(rates.isEmpty());
    }

    /**
     * Hits the real CoinGecko API. Run manually to verify the endpoint contract hasn't changed.
     * Ignored by default so CI doesn't depend on an external service.
     */
    @org.junit.Ignore("Requires live CoinGecko API access")
    @Test
    public void liveApiReturnsValidUsdcRate() {
        CoinGecko provider = new CoinGecko();
        Set<ExchangeRate> rates = provider.doGet();

        assertFalse("Expected at least one rate from CoinGecko", rates.isEmpty());
        ExchangeRate usdcRate = null;
        for (ExchangeRate rate : rates) {
            if ("USDC".equals(rate.getCurrency())) {
                usdcRate = rate;
                break;
            }
        }
        assertNotNull("USDC rate should be present", usdcRate);
        assertTrue("USDC rate should be positive", usdcRate.getPrice() > 0);
        assertTrue("USDC rate should be less than 1 BTC", usdcRate.getPrice() < 1.0);
        assertTrue("USDC rate should be reasonable (> 1e-7)", usdcRate.getPrice() > 1e-7);
    }

    private static Map<String, Map<String, Double>> buildResponse(String cgId, Double price) {
        Map<String, Double> btcPrices = new HashMap<>();
        btcPrices.put(cgId, price);

        Map<String, Map<String, Double>> response = new HashMap<>();
        response.put("bitcoin", btcPrices);
        return response;
    }
}
