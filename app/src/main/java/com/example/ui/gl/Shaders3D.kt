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
            float y = clamp((vScreenPos.y + 0.12) * 0.95, 0.0, 1.0);
            float az = vScreenPos.x * 1.18 + uCamYaw;

            // Mature Los Santos golden-hour sky palette
            vec3 zenith = mix(vec3(0.05, 0.10, 0.22), vec3(0.24, 0.36, 0.54), uIsSnow);
            vec3 upperSky = mix(vec3(0.16, 0.22, 0.39), vec3(0.42, 0.54, 0.70), uIsSnow);
            vec3 midSky = mix(vec3(0.50, 0.28, 0.34), vec3(0.62, 0.72, 0.84), uIsSnow);
            vec3 horizon = mix(vec3(0.95, 0.50, 0.26), vec3(0.84, 0.89, 0.94), uIsSnow);
            vec3 hazeGold = mix(vec3(1.00, 0.78, 0.46), vec3(0.90, 0.94, 0.98), uIsSnow);

            vec3 sky = mix(hazeGold, horizon, smoothstep(0.0, 0.14, y));
            sky = mix(sky, midSky, smoothstep(0.12, 0.34, y));
            sky = mix(sky, upperSky, smoothstep(0.30, 0.62, y));
            sky = mix(sky, zenith, smoothstep(0.58, 1.0, y));

            // Layered realistic coastal clouds with dark tops and sunlit warm rims
            float band1 = sin(az * 2.6 + uTime * 0.012) * cos(y * 16.0 + sin(az * 1.5));
            float band2 = sin(az * 5.8 - uTime * 0.008 + 1.2) * sin(y * 28.0 + cos(az * 3.1));
            float cloud = smoothstep(0.16, 0.74, band1 * 0.55 + band2 * 0.45);
            float cloudEnv = smoothstep(0.06, 0.20, y) * (1.0 - smoothstep(0.60, 0.92, y));
            float cLit = smoothstep(0.0, 0.5, 0.55 - y);
            vec3 cloudCol = mix(vec3(0.30, 0.26, 0.38), vec3(1.0, 0.70, 0.42), cLit * (1.0 - uIsSnow * 0.6));
            sky = mix(sky, cloudCol, cloud * cloudEnv * 0.46);

            // Setting sun Mie scattering glow & sharp core over western ocean (~yaw = PI)
            float sunDiff = sin((az - 3.14159) * 0.5);
            float sunDist = length(vec2(sunDiff * 2.4, (y - 0.16) * 2.0));
            float wideGlow = exp(-sunDist * 1.7) * (1.0 - uIsSnow * 0.6);
            float corona = exp(-sunDist * 5.8) * (1.0 - uIsSnow * 0.55);
            float disc = 1.0 - smoothstep(0.042, 0.062, sunDist);
            sky += mix(vec3(0.95, 0.45, 0.20), vec3(0.85, 0.92, 1.0), uIsSnow) * wideGlow * 0.36;
            sky += mix(vec3(1.0, 0.86, 0.52), vec3(0.95, 0.98, 1.0), uIsSnow) * corona * 0.62;
            sky = mix(sky, vec3(1.0, 0.97, 0.88), disc * 0.96);

            // Ground horizon haze
            float gFade = smoothstep(-0.08, 0.02, vScreenPos.y);
            vec3 gHaze = mix(vec3(0.18, 0.13, 0.15), vec3(0.62, 0.70, 0.80), uIsSnow);
            sky = mix(gHaze, sky, gFade);

            gl_FragColor = vec4(sky, 1.0);
        }
    """

    const val WORLD_VERTEX_SHADER = """
        uniform mat4 uMVP;
        attribute vec3 aPosition;
        attribute vec3 aNormal;
        attribute vec4 aColor;
        attribute vec2 aUV;

        varying vec3 vWorldPos;
        varying vec3 vWorldNormal;
        varying vec4 vColor;
        varying vec2 vUV;

        void main() {
            vWorldPos = aPosition;
            vWorldNormal = aNormal;
            vColor = aColor;
            vUV = aUV;
            gl_Position = uMVP * vec4(aPosition, 1.0);
        }
    """

    const val WORLD_FRAGMENT_SHADER = """
        precision mediump float;

        uniform sampler2D uTex;
        uniform float uUseTex;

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

        vec3 acesFilm(vec3 x) {
            float a = 2.51;
            float b = 0.03;
            float c = 2.43;
            float d = 0.59;
            float e = 0.14;
            return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
        }

        void main() {
            // Material 4 = Unlit Emissive (beacons, headlights, LED brake bars, sirens, road markings)
            if (uMaterial > 3.5 && uMaterial < 4.5) {
                float dist = length(vWorldPos - uCamPos);
                float fog = clamp((dist - uFogStart * 1.3) / max(uFogEnd * 1.6 - uFogStart, 1.0), 0.0, 0.62);
                vec3 emCol = mix(vColor.rgb, uFogColor, fog * 0.45);
                gl_FragColor = vec4(emCol, vColor.a);
                return;
            }

            vec3 N = normalize(vWorldNormal);
            vec3 L = normalize(uSunDir);
            vec3 V = normalize(uCamPos - vWorldPos);
            vec3 H = normalize(L + V);

            vec3 baseColor = vColor.rgb;
            if (uUseTex > 0.5) {
                vec3 texCol = texture2D(uTex, vUV).rgb;
                // Preserve full crisp window/brick/tile color for facade & roof textures
                if (uMaterial > 0.5 && uMaterial < 1.5) {
                    baseColor = mix(texCol * baseColor, texCol, 0.42);
                } else {
                    baseColor = baseColor * texCol;
                }
            }

            float specStrength = 0.10;
            float shininess = 24.0;
            vec3 emissive = vec3(0.0);

            // Material 1 = Textured skyscraper / GTA house facade (detect bright interior lit windows!)
            if (uMaterial > 0.5 && uMaterial < 1.5) {
                float luma = dot(baseColor, vec3(0.299, 0.587, 0.114));
                float isVertical = 1.0 - abs(N.y);
                float warmLit = smoothstep(0.56, 0.85, luma) * isVertical;
                // Warm evening interior window glow pops realistically against sunset shadows!
                emissive = baseColor * warmLit * 0.85;
                // Sky reflection sheen across vertical glass windows
                float fresnel = pow(max(1.0 - max(dot(N, V), 0.0), 0.001), 3.2);
                baseColor = mix(baseColor, mix(vec3(0.95, 0.58, 0.34), vec3(0.55, 0.72, 0.92), 0.3), fresnel * isVertical * 0.24);
                specStrength = mix(0.08, 0.72, isVertical);
                shininess = 56.0;
                // Ground contact ambient occlusion anchors buildings realistically onto sidewalks!
                float ao = mix(0.60, 1.0, smoothstep(0.0, 28.0, vWorldPos.y));
                baseColor *= ao;
            }
            // Material 2 = Textured gritty asphalt road with damp golden-hour Fresnel sheen
            else if (uMaterial > 1.5 && uMaterial < 2.5) {
                float fresnel = pow(max(1.0 - max(dot(N, V), 0.0), 0.001), 3.5);
                vec3 skyRefl = mix(vec3(0.95, 0.56, 0.32), vec3(0.70, 0.80, 0.92), uIsSnow);
                baseColor = mix(baseColor, skyRefl * 0.55, fresnel * 0.30);
                specStrength = 0.52;
                shininess = 44.0;
            }
            // Material 3 = Animated Pacific coastal ocean water with golden sun shimmer
            else if (uMaterial > 2.5 && uMaterial < 3.5) {
                float w1 = sin(vWorldPos.x * 0.028 + uTime * 1.45 + vWorldPos.z * 0.015);
                float w2 = cos(vWorldPos.z * 0.024 - uTime * 1.15 + vWorldPos.x * 0.018);
                float w3 = sin((vWorldPos.x - vWorldPos.z) * 0.055 + uTime * 2.1);
                float ripple = (w1 + w2 + w3 * 0.6) * 0.38;
                N = normalize(vec3(ripple * 0.14, 1.0, (w1 - w2) * 0.11));
                float fresnel = pow(max(1.0 - max(dot(N, V), 0.0), 0.001), 3.0);
                vec3 deepCol = vec3(0.03, 0.16, 0.28);
                vec3 shallowCol = vec3(0.06, 0.36, 0.50);
                baseColor = mix(deepCol, shallowCol, ripple * 0.5 + 0.5);
                baseColor = mix(baseColor, mix(vec3(0.96, 0.58, 0.34), vec3(0.80, 0.88, 0.96), uIsSnow), fresnel * 0.45);
                specStrength = 1.25;
                shininess = 110.0;
            }
            // Material 5 = Concrete sidewalk / terrain organic matte
            else if (uMaterial > 4.5 && uMaterial < 5.5) {
                specStrength = 0.09;
                shininess = 18.0;
            }
            // Material 6 = Automotive clearcoat metallic paint (sharp sunset reflections!)
            else if (uMaterial > 5.5 && uMaterial < 6.5) {
                float fresnel = pow(max(1.0 - max(dot(N, V), 0.0), 0.001), 2.8);
                vec3 envRefl = mix(vec3(0.98, 0.68, 0.42), vec3(0.45, 0.58, 0.78), clamp(N.y, 0.0, 1.0));
                baseColor = mix(baseColor, envRefl, fresnel * 0.42);
                specStrength = 1.18;
                shininess = 92.0;
            }

            // Directional sunset key light + cool twilight hemisphere bounce
            float ndl = max(dot(N, L), 0.0);
            vec3 sunColor = mix(vec3(1.12, 0.78, 0.50), vec3(0.95, 0.98, 1.0), uIsSnow);
            vec3 skyAmb = mix(vec3(0.28, 0.30, 0.46), vec3(0.55, 0.64, 0.78), uIsSnow);
            vec3 gndAmb = mix(vec3(0.14, 0.11, 0.12), vec3(0.32, 0.36, 0.44), uIsSnow);
            vec3 ambient = mix(gndAmb, skyAmb, N.y * 0.5 + 0.5);

            float spec = pow(max(dot(N, H), 0.0), shininess) * specStrength;
            vec3 lit = baseColor * (ambient * 0.92 + sunColor * ndl * 0.96) + sunColor * spec + emissive;

            // Golden-hour coastal haze fog
            float dist = length(vWorldPos - uCamPos);
            float fogF = clamp((dist - uFogStart) / max(uFogEnd - uFogStart, 1.0), 0.0, 1.0);
            fogF = fogF * fogF;
            vec3 fogged = mix(lit, uFogColor, fogF);

            // ACES filmic tone mapping for crisp mature GTA V contrast
            vec3 mapped = acesFilm(fogged * 1.12);
            gl_FragColor = vec4(mapped, vColor.a);
        }
    """
}
