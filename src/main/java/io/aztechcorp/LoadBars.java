package io.aztechcorp;

import com.fasterxml.jackson.databind.*;

import java.io.InputStream;
import java.util.*;

public class LoadBars {

    public static List<Data.Bar> loadBarsFromClasspath(String resource) throws Exception {
        List<Data.Bar> bars = new ArrayList<>();
        ObjectMapper mapper = new ObjectMapper();

        try (InputStream in = LoadBars.class.getClassLoader().getResourceAsStream(resource)) {
            if (in == null) throw new RuntimeException("Resource not found: " + resource);
            JsonNode arr = mapper.readTree(in);
            for (JsonNode node : arr) {
                JsonNode k = node.get("k");
                if (k != null) {
                    long t = k.get("t").asLong();
                    double o = Double.parseDouble(k.get("o").asText());
                    double h = Double.parseDouble(k.get("h").asText());
                    double l = Double.parseDouble(k.get("l").asText());
                    double c = Double.parseDouble(k.get("c").asText());
                    double v = Double.parseDouble(k.get("v").asText());
                    bars.add(new Data.Bar(t, o, h, l, c, v));
                }
            }
        }
        return bars;
    }


    public static void main(String[] args) throws Exception {
        List<Data.Bar> bars = loadBarsFromClasspath("btcusdt-price-data.json");
        System.out.println("Loaded " + bars.size() + " bars. First close: " + bars.get(0).close);
    }
}
