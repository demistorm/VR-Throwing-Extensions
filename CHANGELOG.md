### Version 1.5.1
- Added realtime toggle to main config screen to enable/disable throwing

## Version 1.5.0
- **Visor** support! All features including offhand throwing are supported
- Added flatscreen throwing (hold q key and release!). Will be refined more in a future update but should be fun :D
- Throws now carry player movement in addition to the throw velocity (physics feel more natural now)
- Fixed projectile spawning behind player when moving forward (this affects accuracy of projectile spawning for all directions, but it is most noticeable going forward)
- Fixed immersive blocks not registering in immersiveMC when placed via throw
- **26.4** support :D
- Added ice balls (26.4) to default throwable projectiles list (may need to manually add if you are copying old configs to 26.4)
- Increase fishing pole casting strength by 30%

### Version 1.4.2
- Added Thrown Item Damage option to Extras screen (cycles through options ON/WEAPONS_ONLY/MOBS_ONLY 
which do the following:
    - **ON:** Default behavior (all thrown items deal damage)
    - **WEAPONS_ONLY:** Only thrown weapons (items that do more than 1 damage) will deal damage, 
    random items like say dirt blocks or armor won't hurt when tossing at another player or a mob
    - **MOBS_ONLY:** Tada, all items deal damage but only to mobs! No more tossing some more netherrack while 
    bridging and sending your buddy into a sea of lava...
- Added support for **26.3** :D

### Version 1.4.1
- Added throwable liquid buckets to the place block effect! (lava, water, fish-in-buckets, etc)
- **26.1** support :D

## Version 1.4.0
#### Additions
- Added [LambDynamicLights](https://modrinth.com/mod/lambdynamiclights) support for thrown torches/lanterns!
- Offhand throwing! **Needs to be bound in SteamVR controller settings.** Supports all the same features from the main hand throwing!
- Rebindable throwing and throw stack binds! Set them in the SteamVR modded binds tab and then change their 
vanilla keybind to something you don't use and viola!
- Added Server Authoritative option to the mod's config. Setting it to false will allow players on the server to
choose their own VTE settings
- Added a message on server join listing what VTE features are enabled

#### Changes
- Configs now properly update on update first run
- Fix held lit TNT from exploding even after throw is canceled
- Dropped 1.21.8, 1.21.4, and 1.19.2 support (sorry, I just don't have enough time to update all of them forever)

---

## Version 1.3.0
- Added option to place blocks when thrown
- Added throwable projectiles! Works for vanilla and modded items!
- Throwable TNT! Flint&Steel in the offhand, tnt in the main hand. Throw them like grenades! (it is very fun)
- Added /addProjectileItemID command to automatically add the held item to the throwable projectile list
- Added /itemID command to check the ID of an item
- Added /itemInfo (1.21.1+) to view item's ID and extra info that might be helpful
- Disabled Vivecraft's Climbing Claws and Jumping boots by default
- Reorganized config menu with toggles for all new options
- Added immersiveMC projectile bypass (kinda). Enables items 
that immersiveMC compatibility blocks in case users disabled immersiveMC's throwing and would rather use this mod's
- Added "Throw Conflicting Items" option to give a way to throw things like bows/crossbows/climbing claws

---

- Also made a [wiki](https://github.com/demistorm/VR-Throwing-Extensions/wiki) with more details about 
everything in VTE!