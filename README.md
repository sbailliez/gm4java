# gm4java

GraphicsMagick interactive (`gm batch`) mode Java integration.

Original blog post: http://kennethxu.blogspot.com/2013/03/integrate-java-and-graphicsmagick.html

## Requirements

- **Java 25+**
- **GraphicsMagick** (`gm`) installed and available on `PATH` (or configured via `setGMPath(...)`)

## Usage

### Pooled service (recommended)

```java
GMConnectionPoolConfig config = new GMConnectionPoolConfig();
config.setMaxActive(8);
config.setCommandTimeout(Duration.ofSeconds(30));

try (PooledGMService service = new PooledGMService(config)) {
    String info = service.execute("identify", "-ping", "-format", "%w %h %m", "input.png");
    service.execute("convert", "input.png", "-resize", "300x300", "output.png");
}
```

### Simple (one-shot process) service

```java
try (SimpleGMService service = new SimpleGMService()) {
    service.execute("convert", "input.png", "-resize", "300x300", "output.png");
}
```

## Building & Testing

```bash
mvn verify javadoc:javadoc
```

`GMIntegrationTest` runs automatically when `gm` is available on `PATH` and is skipped otherwise.
