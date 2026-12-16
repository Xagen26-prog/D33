# Ashen Character Forge

The first version of the Ashen Character Forge lives in the platform-neutral `core` module.

## Design goals

- Generate original character designs from a numeric seed.
- Keep Android and Windows on the same appearance recipe.
- Separate visual appearance from combat statistics and equipment bonuses.
- Keep generated output deterministic so saves, previews, loot inspection and screenshots can reproduce it.
- Support three hero silhouettes and four rarity tiers.

## Generated features

Each recipe contains body proportions, face shape, hair/headgear style, hair and eye colors, armor silhouette, primary/secondary material colors, metal and accent colors, shoulder armor, cape, weapon silhouette, emblem, ornament level and rarity glow.

The generator biases the silhouette by archetype: broad shoulders for the warrior, a robe-forward torso for the mage and a more mobile lower-body silhouette for the ranger. Rarity increases visual ornamentation and glow without changing gameplay power.

## API

```java
CharacterForge.Appearance appearance =
        CharacterForge.generate(characterSeed, heroClass, itemRarity);
long stableKey = appearance.signature();
```

The same seed, archetype and rarity always return the same immutable recipe. Different seeds produce different visual combinations.

## Rendering pipeline

The forge intentionally returns renderer-independent data rather than Android Canvas or Java2D objects. The next integration layer consumes the same recipe on both platforms:

1. Build layered body, head, hair and armor shapes.
2. Apply the generated material palette and surface highlights.
3. Attach equipment and class-specific weapon silhouettes.
4. Add rarity ornaments and restrained glow.
5. Animate the shared skeleton / pose parameters.
6. Cache rendered frames by appearance signature and animation state.

This first commit establishes and tests the shared procedural design core. It does not yet replace the existing hero drawings; platform rendering integration is the next stage.
