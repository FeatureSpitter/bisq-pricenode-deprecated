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
import bisq.price.spot.ExchangeRateProvider;

import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.annotation.Order;
import org.springframework.http.RequestEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Duration;

import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Fetches stablecoin prices from CoinGecko's free API. Bypasses the bisq-core
 * {@code Altcoins.ALL_SUPPORTED} filter so stablecoins like USDC can be served
 * without updating the legacy dependency.
 *
 * CoinGecko returns "1 BTC = X stablecoin units". The pricenode format needs
 * "1 stablecoin unit = Y BTC", so we invert: {@code Y = 1 / X}.
 */
@Component
@Order(5)
class CoinGecko extends ExchangeRateProvider {

    private static final Map<String, String> STABLECOINS;
    static {
        Map<String, String> m = new HashMap<>();
        m.put("usdc", "USDC");
        STABLECOINS = Collections.unmodifiableMap(m);
    }

    private final RestTemplate restTemplate = new RestTemplate();

    public CoinGecko() {
        super("COINGECKO", "coingecko", Duration.ofMinutes(2));
    }

    @Override
    public Set<ExchangeRate> doGet() {
        Map<String, Map<String, Double>> response = fetchPrices();
        return convertToExchangeRates(response, new Date().getTime(), getName());
    }

    static Set<ExchangeRate> convertToExchangeRates(
            Map<String, Map<String, Double>> response, long timestampMs, String providerName) {
        if (response == null) {
            return Collections.emptySet();
        }

        Map<String, Double> btcPrices = response.get("bitcoin");
        if (btcPrices == null) {
            return Collections.emptySet();
        }

        Set<ExchangeRate> rates = new HashSet<>();

        for (Map.Entry<String, Double> entry : btcPrices.entrySet()) {
            String cgId = entry.getKey();
            Double priceInStablecoin = entry.getValue();
            String bisqCode = STABLECOINS.get(cgId);

            if (bisqCode != null && priceInStablecoin != null && priceInStablecoin > 0) {
                double btcPriceOfOneUnit = 1.0 / priceInStablecoin;
                rates.add(new ExchangeRate(bisqCode, btcPriceOfOneUnit, timestampMs, providerName));
            }
        }

        return rates;
    }

    private Map<String, Map<String, Double>> fetchPrices() {
        String vsCurrencies = String.join(",", STABLECOINS.keySet());

        return restTemplate.exchange(
            RequestEntity
                .get(UriComponentsBuilder
                    .fromUriString("https://api.coingecko.com/api/v3/simple/price")
                    .queryParam("ids", "bitcoin")
                    .queryParam("vs_currencies", vsCurrencies)
                    .build()
                    .toUri())
                .build(),
            new ParameterizedTypeReference<Map<String, Map<String, Double>>>() {
            }
        ).getBody();
    }
}
