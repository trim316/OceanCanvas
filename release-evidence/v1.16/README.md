# Cross-dimension project validation

Minecraft Java 26.2, Java 25, Fabric Loader 0.19.3 and Fabric API 0.157.0+26.2. Source cdf531c5ac5c9907d600b70aeba3681482fb0ee5. The production Gradle build passed 57 tests with no skips or failures. Run python scripts/native/atlas_checks.py at the repo root to verify the artifact against the saved examples.

The dedicated server fixture e upgraded a disposable V1.15 world with historical task links. It placed a high block at identical coordinates in Ruby and Cove to exercise the landform classifier. Each canvas recorded a biome and shoreline. Repeat scans created zero additional records. Fixture d reopened a copy of the same scenario, checked deduplication after restart, confirmed a Ruby lock and advanced 6,100 server ticks with no logged-in players. The automatic Timeline snapshot includes the changed Ruby region.

The verified client entered Ruby, opened Projects, rendered Atlas and exported the attached map in Minecraft. The SVG contains two Ruby pins. The separate shared JSON retains both canvases and two original tasks. These are synthetic test data. Each lab hash is from the installed JAR. See scripts/native/multidimension for the test harnesses.

No generator changes. Performance evidence is inherited from the original Overworld tests and V1.15 Studio benchmark. The tests do not certify concurrent maximum jobs, a whole-world offline feature inventory, third-party dimension ownership, or per-dimension planning overlays.
