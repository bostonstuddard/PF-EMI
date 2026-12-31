# PF-EMI

PF-EMI maintains [EMI](https://github.com/emilyploszaj/emi) for newer Minecraft versions. Select the branch matching your Minecraft version to build from source. The [ProjectFlint branch](https://github.com/bostonstuddard/PF-EMI/tree/projectflint-emi) contains the separate ProjectFlint integration.

## Port credits

- [Emi and the EMI contributors](https://github.com/emilyploszaj/emi) created the original mod. See the [MIT license](LICENSE).
- [ConcerroX's 1.21.11 port](https://github.com/emilyploszaj/emi/pull/1169) provided the starting point for PF-EMI's first 1.21.11 release.
- [link-fgfgui's EMI fork](https://github.com/link-fgfgui/emi/tree/26.1) provided the basis for the 26.x ports, including the original [AE2 Inscriber fix](https://github.com/link-fgfgui/emi/commit/7154585b3499ed141d5d36c3d93753d4c00e1012). Its [JEI integration](https://github.com/link-fgfgui/emi/commit/ed1259d7bde9e9532ca003d7f5c2bfef955bbc6e) also draws on Dabolus's MEMI.

## About EMI
EMI is a featureful and accessible item and recipe viewer for Minecraft.

![EMI Interface](https://user-images.githubusercontent.com/14813658/224562247-1588064e-39ef-475a-9108-d7a357af6939.png)

![Recipe Tree](https://user-images.githubusercontent.com/14813658/224562258-1a5ee67a-fd7f-489f-9eed-ae67c184ddac.png)

## Developers
To add EMI to your project as a dependency you need to add the following to your `build.gradle`:
```gradle
repositories {
	maven {
		name = "TerraformersMC"
		url = "https://maven.terraformersmc.com/"
	}
}
```

How EMI gets added to your dependencies varies based on modloader and setup.
The Gradle property `emi_version` should be something like `1.0.0+1.19.4` with EMI's version and Minecraft's version.
Here are common dependency setups for different loaders and build systems.

```gradle
dependencies {
	// Fabric
	modCompileOnly "dev.emi:emi-fabric:${emi_version}:api"
	modLocalRuntime "dev.emi:emi-fabric:${emi_version}"

	// Forge (see below block as well if you use Forge Gradle)
	compileOnly fg.deobf("dev.emi:emi-forge:${emi_version}:api")
	runtimeOnly fg.deobf("dev.emi:emi-forge:${emi_version}") 

	// NeoForge
	compileOnly "dev.emi:emi-neoforge:${emi_version}:api"
	runtimeOnly "dev.emi:emi-neoforge:${emi_version}" 

	// Architectury
	modCompileOnly "dev.emi:emi-xplat-intermediary:${emi_version}:api"

	// MultiLoader Template/VanillaGradle
	compileOnly "dev.emi:emi-xplat-mojmap:${emi_version}:api"
}
```

For Forge Gradle users, you will need to enable Mixin refmaps in your client sourceset. This can be done by adding 2 lines inside of your client runs, to look like below.

```gradle
runs {
	client {
		// Add these two lines
		property 'mixin.env.remapRefMap', 'true'
		property 'mixin.env.refMapRemappingFile', "${projectDir}/build/createSrgToMcp/output.srg"

		// The rest of the code that was already here
		// ...
	}
}
```
