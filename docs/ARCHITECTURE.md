# Architecture
- `core/` pure Kotlin + jsoup: models, URL policy, classifier, listing/detail parsers, filters.
- `extension/` host adapter, preferences, network interceptor. Compiles `core/` sources into the APK.
No separate HTTP stack or custom cache; the host's OkHttp client is reused.
