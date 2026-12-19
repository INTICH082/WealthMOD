# Third-Party Notices

**Minecraft Wealth** is licensed under the **MIT License** (see `LICENSE`).

No third-party copyleft libraries are bundled in the released jars — all charts are rendered directly using the standard JDK `java.awt.Graphics2D` API, the optional Discord webhook uses `java.net.http.HttpClient`, and the optional web dashboard uses `com.sun.net.httpserver.HttpServer`.

The Fabric jar embeds only the project's own `:common` module via jar-in-jar (`META-INF/jars/`).
