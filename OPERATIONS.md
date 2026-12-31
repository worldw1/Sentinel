# Server operator checklist

Sentinel 2.2.4 · Paper 1.21.11 · [worldw1](https://github.com/worldw1/Sentinel)

For Paper 1.21.11 and Java 21. Work on a staging copy first. Keep credentials and private player records outside public issues.

## Install one plugin build and verify startup

Download the JAR and SHA256SUMS from the [2.2.4 release](https://github.com/worldw1/Sentinel/releases/tag/v2.2.4). Compare the JAR digest with its own line in the checksum file.

Stop Paper, back up the plugin directory and place one Sentinel JAR in `plugins/`. Start Paper and check the loaded version and `/sentinel status`. Keep the previous build outside the plugin directory.

> On macOS, run `shasum -a 256 Sentinel-2.2.4.jar` in the download folder. Compare the complete digest before installing.
