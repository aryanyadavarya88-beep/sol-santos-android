package com.example.ui.gl

object Shaders3D {

    const val SKY_VERTEX_SHADER = """
        attribute vec2 aPosition;
        varying vec2 vScreenPos;
        void main() {
            vScreenPos = aPosition;
            gl_Position = vec4(aPosition, 0.9999, 1.0);
        }
    """

    const val SKY_FRAGMENT_SHADER = """
        precision mediump float;
        varying vec2 vScreenPos;
        uniform float uCamYaw;
        uniform float uTime;
        uniform float uIsSnow;

        void main() {
            float y = clamp((vScreenPos.y + 0.12) * 0.92, 0.0, 1.0);
            float az = vScreenPos.x * 1.15 + uCamYaw;

            vec3 zenith = mix(vec3(0.06, 0.11, 0.27), vec3(0.28, 0.42, 0.62), uIsSnow);
            vec3 midSky = mix(vec3(0.35, 0.20, 0.38), vec3(0.55, 0.67, 0.80), uIsSnow);
            vec3 horizon = mix(vec3(0.95, 0.48, 0.24), vec3(0.82, 0.88, 0.94), uIsSnow);
            vec3 lowGlow = mix(vec3(1.00, 0.78, 0.42), vec3(0.88, 0.92, 0.97), uIsSnow);

            vec3 sky = mix(lowGlow, horizon, smoothstep(0.0, 0.18, y));
            sky = mix(sky, midSky, smoothstep(0.14, 0.48, y));
            sky = mix(sky, zenith, smoothstep(0.42, 0.98, y));

            // Dramatic wispy sunset clouds
            float c1 = sin(az * 3.1 + uTime * 0.015) * cos(y * 14.0 + sin(az * 1.7));
            float c2 = sin(az * 6.3 - uTime * 0.01 + 1.4) * sin(y * 22.0);
            float cloudMask = smoothstep(0.18, 0.72, c1 * 0.6 + c2 * 0.4);
            cloudMask *= smoothstep(0.08, 0.24, y) * (1.0 - smoothstep(0.65, 0.95, y));
            vec3 cloudCol = mix(vec3(1.0, 0.68, 0.40), vec3(0.95, 0.97, 1.0), uIsSnow);
            sky = mix(sky, cloudCol, cloudMask * 0.38);

            // Setting sun disc in the western coastal direction (~yaw = PI)
            float sunDiff = sin((az - 3.14159) * 0.5);
            float sunDist = length(vec2(sunDiff * 2.2, (y - 0.16) * 1.8));
            float halo = exp(-sunDist * 3.6) * (1.0 - uIsSnow * 0.55);
            float disc = 1.0 - smoothstep(0.065, 0.088, sunDist);
            vec3 sunColor = mix(vec3(1.0, 0.88, 0.55), vec3(0.95, 0.98, 1.0), uIsSnow);
            sky += sunColor * halo * 0.55;
            sky = mix(sky, vec3(1.0, 0.97, 0.86), disc * 0.95);

            // Below horizon dark haze
            float groundFade = smoothstep(-0.08, 0.02, vScreenPos.y);
            vec3 groundFog = mix(vec3(0.18, 0.12, 0.16), vec3(0.62, 0.70, 0.80), uIsSnow);
            sky = mix(groundFog, sky, groundFade);

            gl_FragColor = vec4(sky, 1.0);
        }
    """

    const val WORLD_VERTEX_SHADER = """
        uniform mat4 uMVP;
        uniform mat4 uModel;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec4 aColor;
        attribute vec2 aUV;

        varying vec3 vWorldPos;
        varying vec3 vWorldNormal;
        varying vec4 vColor;
        varying vec2 vUV;

        void main() {
            vec4 wp = uModel * vec4(aPosition, 1.0);
            vWorldPos = wp.xyz;
            vWorldNormal = aNormal;
            vColor = aColor;
            vUV = aUV;
            gl_Position = uMVP * vec4(aPosition, 1.0);
        }
    """

    const val WORLD_FRAGMENT_SHADER = """
        precision mediump float;

        uniform vec3 uCamPos;
        uniform vec3 uSunDir;
        uniform vec3 uFogColor;
        uniform float uFogStart;
        uniform float uFogEnd;
        uniform float uTime;
        uniform float uMaterial;
        uniform float uIsSnow;

        varying vec3 vWorldPos;
        varying vec3 vWorldNormal;
        varying vec4 vColor;
        varying vec2 vUV;

        float hash21(vec2 p) {
            p = fract(p * vec2(123.34, 456.21));
            p += dot(p, p + 45.32);
            return fract(p.x * p.y);
        }

        void main() {
            // Material 4 = Emissive unlit (beacons, headlights, sirens, particles, sun glow)
            if (uMaterial > 3.5 && uMaterial < 4.5) {
                float dist = length(vWorldPos - uCamPos);
                float fog = clamp((dist - uFogStart * 1.4) / max(uFogEnd * 1.6 - uFogStart, 1.0), 0.0, 0.55);
                vec3 emCol = mix(vColor.rgb, uFogColor, fog * 0.4);
                gl_FragColor = vec4(emCol, vColor.a);
                return;
            }

            vec3 N = normalize(vWorldNormal);
            vec3 L = normalize(uSunDir);
            vec3 V = normalize(uCamPos - vWorldPos);
            vec3 H = normalize(L + V);

            vec3 baseColor = vColor.rgb;
            float specStrength = 0.08;
            float shininess = 24.0;
            vec3 emissive = vec3(0.0);

            // Material 1 = Procedural glowing skyscraper facade & windows
            if (uMaterial > 0.5 && uMaterial < 1.5) {
                float isVertical = 1.0 - abs(N.y);
                if (isVertical > 0.5) {
                    vec2 cell = fract(vUV);
                    vec2 cellId = floor(vUV);
                    float winX = step(0.16, cell.x) * step(cell.x, 0.84);
                    float winY = step(0.22, cell.y) * step(cell.y, 0.82);
                    float isWin = winX * winY;
                    float rnd = hash21(cellId);
                    float lit = step(0.46, rnd);
                    vec3 warmLight = mix(vec3(1.0, 0.78, 0.42), vec3(0.65, 0.88, 1.0), step(0.80, rnd));
                    vec3 darkGlass = mix(vec3(0.08, 0.14, 0.24), vec3(0.24, 0.34, 0.46), 0.35 + 0.3 * sin(vUV.y * 0.5));
                    // Subtle sky sunset reflection on glass panes
                    float reflectTint = clamp(0.2 + 0.45 * (1.0 - max(dot(N, V), 0.0)), 0.0, 0.7);
                    vec3 winGlass = mix(darkGlass, vec3(0.95, 0.58, 0.32), reflectTint * 0.45);
                    baseColor = mix(baseColor * 0.78, winGlass, isWin);
                    emissive = warmLight * (isWin * lit * (0.72 + 0.18 * sin(rnd * 20.0 + uTime * 0.4)));
                    specStrength = mix(0.05, 0.65, isWin);
                    shininess = mix(12.0, 64.0, isWin);
                } else {
                    // Rooftop concrete/tar subtle grid
                    vec2 rg = fract(vUV * 0.35);
                    float seam = step(0.96, rg.x) + step(0.96, rg.y);
                    baseColor = mix(baseColor, baseColor * 0.72, clamp(seam, 0.0, 1.0) * 0.45);
                    specStrength = 0.06;
                }
            }
            // Material 2 = Gritty asphalt road with sheen & markings texture
            else if (uMaterial > 1.5 && uMaterial < 2.5) {
                float noise = hash21(floor(vUV * 6.0));
                baseColor *= (0.91 + noise * 0.18);
                // Slight sunset wet-road specular reflection
                specStrength = 0.34;
                shininess = 32.0;
            }
            // Material 3 = Animated coastal ocean water
            else if (uMaterial > 2.5 && uMaterial < 3.5) {
                float w1 = sin(vWorldPos.x * 0.032 + uTime * 1.45 + vWorldPos.z * 0.015);
                float w2 = cos(vWorldPos.z * 0.028 - uTime * 1.1 + vWorldPos.x * 0.018);
                float ripple = (w1 + w2) * 0.5;
                N = normalize(vec3(ripple * 0.12, 1.0, (w1 - w2) * 0.09));
                baseColor = mix(vec3(0.04, 0.25, 0.42), vec3(0.09, 0.44, 0.62), ripple * 0.5 + 0.5);
                specStrength = 0.95;
                shininess = 96.0;
            }
            // Material 5 = Sidewalk concrete paving / terrain noise
            else if (uMaterial > 4.5 && uMaterial < 5.5) {
                vec2 tile = fract(vUV);
                float line = step(0.95, tile.x) + step(0.95, tile.y);
                float grain = hash21(floor(vUV * 3.0));
                baseColor *= (0.92 + grain * 0.14);
                baseColor = mix(baseColor, baseColor * 0.72, clamp(line, 0.0, 1.0) * 0.4);
                specStrength = 0.07;
            }
            // Material 6 = Glossy automotive metallic paint
            else if (uMaterial > 5.5 && uMaterial < 6.5) {
                float fresnel = pow(max(1.0 - max(dot(N, V), 0.0), 0.001), 3.0);
                baseColor = mix(baseColor, vec3(1.0, 0.76, 0.52), fresnel * 0.28);
                specStrength = 0.85;
                shininess = 72.0;
            }

            // Directional sunset sunlight + hemisphere sky/ground ambient bounce
            float ndl = max(dot(N, L), 0.0);
            vec3 sunColor = mix(vec3(1.0, 0.76, 0.52), vec3(0.94, 0.97, 1.0), uIsSnow);
            vec3 skyAmb = mix(vec3(0.32, 0.28, 0.44), vec3(0.55, 0.65, 0.78), uIsSnow);
            vec3 gndAmb = mix(vec3(0.18, 0.13, 0.14), vec3(0.36, 0.40, 0.48), uIsSnow);
            vec3 ambient = mix(gndAmb, skyAmb, N.y * 0.5 + 0.5);

            float spec = pow(max(dot(N, H), 0.0), shininess) * specStrength;
            vec3 litColor = baseColor * (ambient * 0.95 + sunColor * ndl * 0.92) + sunColor * spec + emissive;

            // Golden-hour distance atmospheric fog
            float dist = length(vWorldPos - uCamPos);
            float fogFactor = clamp((dist - uFogStart) / max(uFogEnd - uFogStart, 1.0), 0.0, 1.0);
            fogFactor = fogFactor * fogFactor;
            vec3 finalColor = mix(litColor, uFogColor, fogFactor);

            gl_FragColor = vec4(finalColor, vColor.a);
        }
    """
}
