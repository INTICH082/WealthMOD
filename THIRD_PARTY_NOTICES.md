# Third-Party Notices

The Fabric build of **Minecraft Wealth** bundles the following third-party libraries via jar-in-jar (`include` in `fabric/build.gradle`):

## XChart 3.8.7
- Project: https://github.com/knowm/XChart
- Artifact: `org.knowm.xchart:xchart:3.8.7`
- License: **Apache License 2.0** (https://www.apache.org/licenses/LICENSE-2.0)

## VectorGraphics2D 0.13
- Project: https://github.com/eseifert/vectorgraphics2d
- Artifact: `de.erichseifert.vectorgraphics2d:VectorGraphics2D:0.13`
- License: **GNU Lesser General Public License v3.0 or later (LGPL-3.0-or-later)** (https://www.gnu.org/licenses/lgpl-3.0.html)
- Note: Bundled unmodified as a jar-in-jar dependency (`META-INF/jars/`) required by XChart. Users may replace the bundled jar inside `META-INF/jars/` with a compatible version.

The remainder of Minecraft Wealth is licensed under the **MIT License** (see `LICENSE`).
