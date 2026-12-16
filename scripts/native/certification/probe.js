var height = wp.getHeightMap().fromFile("D:/OCGate55/render/OceanProbe_Out.png").go();
var fmt = wp.getMapFormat().withId("org.pepsoft.anvil.1.20.5").go();
var world = wp.createWorld().fromHeightMap(height).scale(25).shift(0,0).fromLevels(0,65535).toLevels(41,106).withWaterLevel(62).withMapFormat(fmt).withLowerBuildLimit(-64).withUpperBuildLimit(320).go();
world.setName("OCProbe");
wp.saveWorld(world).toFile("D:/OCGate55/OCProbe.world").go();
wp.exportWorld(world).toDirectory("D:/OCGate55/export").go();
print("OC_WP_EXPORT_OK");
