package run.teraya.foregroundgeolocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class ProviderRegistry {

    private final Map<String, LocationProvider.Factory> factories = new LinkedHashMap<>();

    void register(LocationProvider.Factory factory) {
        factories.put(factory.id(), factory);
    }

    LocationProvider.Factory find(String id) {
        return factories.get(id);
    }

    List<LocationProvider.Factory> all() {
        return new ArrayList<>(factories.values());
    }
}
