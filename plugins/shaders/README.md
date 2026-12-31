<!--
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
-->
# Shaders Plugin

The `shaders` plugin enables the use of custom SKSL (Skia Shading Language) shaders in Kubriko. It allows for high-performance visual effects applied to individual layers or the entire scene.

## Features

- **SKSL Support**: Write custom shaders using the Skia Shading Language.
- **Layer-based Application**: Apply shaders to specific actor layers or as global post-processing effects.
- **Dynamic Uniforms**: Update shader parameters (uniforms) in real-time from your Kotlin code.
- **Built-in Effects**: Includes a collection of ready-to-use shaders like Blur, Ripple, Chromatic Aberration, and more.
- **Content Access**: `ContentShader` allows effects to read the existing scene content as an input texture.

## Usage

### 1. Register the Manager

Add the `ShaderManager` to your `Kubriko` instance:

```kotlin
val kubriko = Kubriko.newInstance(
    ShaderManager.newInstance(),
    // ... other managers
)
```

### 2. Implement a Shader

Create an actor or an object that implements the `Shader` interface:

```kotlin
class MyEffect : Actor, ContentShader<MyEffect.State> {

    override val shaderCode = """
        uniform shader content;
        uniform vec2 resolution;
        uniform float threshold;

        vec4 main(vec2 fragCoord) {
            vec4 color = content.eval(fragCoord);
            // ... effect logic
            return color;
        }
    """.trimIndent()

    override val shaderState = State()

    class State : Shader.State {
        var threshold = 0.5f

        override fun ShaderUniformProvider.applyUniforms() {
            uniform("threshold", threshold)
        }
    }

    override val shaderCache = Shader.Cache()
}
```

A shader that isn't a `ContentShader` fills its whole layer. If it paints only a part of it, return that part from the state's `drawBounds` (a `ShaderBounds` to update as the effect moves), and the rest of the layer costs nothing.

### 3. Compile Shaders Ahead

A shader is compiled when it is first drawn, which can drop frames. For an effect that only appears on an event, ask for that behind a loading screen, and wait until `isPreparing` is false:

```kotlin
shaderManager.prepare(listOf(rainShader, explosionShader))
```

They are drawn into the viewport, so it has to stay under the loading screen rather than be replaced by it:

```kotlin
Box {
    KubrikoViewport(kubriko = kubriko)
    if (shaderManager.isPreparing.collectAsState().value) LoadingScreen()
}
```

### 4. Use Built-in Shaders

The plugin comes with several pre-implemented effects:

```kotlin
val blurEffect = BlurShader(BlurShader.State(blurHorizontal = 10f, blurVertical = 10f))
val vignetteEffect = VignetteShader(VignetteShader.State(intensity = 20f))

// Shaders are Actors, so you can add them to the engine
actorManager.add(blurEffect)
```

## Platform support

- **Android**: SKSL shaders require Android 13 (API 33); `ShaderManager.areShadersSupported` is `false` below that, and shaders have no effect. `BlurShader` uses the native blur and works from Android 12 (API 31), even though `areShadersSupported` is still `false` on API 31–32. A content shader that reads beyond the edge of its layer gets transparent pixels, but on Android 13 the edge's own repeated: clamp the coordinates to the resolution where that shows.
- **Desktop, iOS, Web**: every shader is supported.

## Included Shaders

The following shaders are available out-of-the-box in the `com.pandulapeter.kubriko.shaders.collection` package:

- **BlurShader**: Gaussian-like blur effect.
- **ChromaticAberrationShader**: Color-splitting effect often used for glitches or lenses.
- **RippleShader**: Animated water ripple effect.
- **VignetteShader**: Darkens the corners of the screen.
- **ComicShader**: A stylized "dot" or "halftone" print effect.
- **SmoothPixelationShader**: High-quality pixelation effect.

## Credit

The built-in shader collection is inspired by and adapted from the following amazing resources:
- [Photo-FX by manuel-martos](https://github.com/manuel-martos/Photo-FX)
- [agsl-fun by jurajkusnier](https://github.com/jurajkusnier/agsl-fun)
- [shady by drinkthestars](https://github.com/drinkthestars/shady)

## Public Artifact

The artifact for this module is:
`io.github.pandulapeter.kubriko:plugin-shaders`
