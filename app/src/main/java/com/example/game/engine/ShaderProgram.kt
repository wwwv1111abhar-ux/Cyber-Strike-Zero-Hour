package com.example.game.engine

import android.opengl.GLES20
import android.util.Log

/**
 * Custom OpenGL ES 2.0 shaders delivering:
 * 1) LitShader: Directional key light + sky/ground hemisphere ambient +
 *    dynamic muzzle/explosion point light + Blinn-Phong specular rim +
 *    exponential atmospheric distance fog + emissive self-illumination.
 * 2) UnlitShader: Fast emissive/alpha-blended particles, tracers, lasers,
 *    muzzle flashes, shockwaves, sky dome gradient, and ground shadows.
 */
class LitShader {
    val programId: Int
    val aPos: Int
    val aNormal: Int
    val aUv: Int
    val uMvp: Int
    val uModel: Int
    val uNormalMat: Int
    val uColor: Int
    val uUvScale: Int
    val uEmissive: Int
    val uSpecular: Int
    val uCamPos: Int
    val uLightDir: Int
    val uDynLightPos: Int
    val uDynLightColor: Int
    val uDynLightIntensity: Int
    val uFogColor: Int
    val uFogDensity: Int
    val uTex: Int

    init {
        programId = ShaderCompiler.createProgram(VERTEX_SRC, FRAGMENT_SRC)
        aPos = GLES20.glGetAttribLocation(programId, "aPos")
        aNormal = GLES20.glGetAttribLocation(programId, "aNormal")
        aUv = GLES20.glGetAttribLocation(programId, "aUv")
        uMvp = GLES20.glGetUniformLocation(programId, "uMvp")
        uModel = GLES20.glGetUniformLocation(programId, "uModel")
        uNormalMat = GLES20.glGetUniformLocation(programId, "uNormalMat")
        uColor = GLES20.glGetUniformLocation(programId, "uColor")
        uUvScale = GLES20.glGetUniformLocation(programId, "uUvScale")
        uEmissive = GLES20.glGetUniformLocation(programId, "uEmissive")
        uSpecular = GLES20.glGetUniformLocation(programId, "uSpecular")
        uCamPos = GLES20.glGetUniformLocation(programId, "uCamPos")
        uLightDir = GLES20.glGetUniformLocation(programId, "uLightDir")
        uDynLightPos = GLES20.glGetUniformLocation(programId, "uDynLightPos")
        uDynLightColor = GLES20.glGetUniformLocation(programId, "uDynLightColor")
        uDynLightIntensity = GLES20.glGetUniformLocation(programId, "uDynLightIntensity")
        uFogColor = GLES20.glGetUniformLocation(programId, "uFogColor")
        uFogDensity = GLES20.glGetUniformLocation(programId, "uFogDensity")
        uTex = GLES20.glGetUniformLocation(programId, "uTex")
    }

    fun release() {
        GLES20.glDeleteProgram(programId)
    }

    companion object {
        private const val VERTEX_SRC = """
            attribute vec3 aPos;
            attribute vec3 aNormal;
            attribute vec2 aUv;

            uniform mat4 uMvp;
            uniform mat4 uModel;
            uniform mat3 uNormalMat;
            uniform vec2 uUvScale;

            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec2 vUv;

            void main() {
                vec4 wp = uModel * vec4(aPos, 1.0);
                vWorldPos = wp.xyz;
                vNormal = normalize(uNormalMat * aNormal);
                vUv = aUv * uUvScale;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT_SRC = """
            precision mediump float;

            varying vec3 vWorldPos;
            varying vec3 vNormal;
            varying vec2 vUv;

            uniform vec3 uColor;
            uniform float uEmissive;
            uniform float uSpecular;
            uniform vec3 uCamPos;
            uniform vec3 uLightDir;
            uniform vec3 uDynLightPos;
            uniform vec3 uDynLightColor;
            uniform float uDynLightIntensity;
            uniform vec3 uFogColor;
            uniform float uFogDensity;
            uniform sampler2D uTex;

            void main() {
                vec3 texSample = texture2D(uTex, vUv).rgb;
                vec3 baseColor = uColor * texSample;

                vec3 N = normalize(vNormal);
                vec3 L = normalize(uLightDir);
                vec3 V = normalize(uCamPos - vWorldPos);
                vec3 H = normalize(L + V);

                // Hemisphere ambient (cool cyber sky + warm industrial bounce)
                float hemi = N.y * 0.5 + 0.5;
                vec3 ambient = mix(vec3(0.20, 0.22, 0.27), vec3(0.42, 0.55, 0.72), hemi);

                // Key directional light
                float ndl = max(dot(N, L), 0.0);
                vec3 keyLight = vec3(0.88, 0.94, 1.05) * ndl * 0.78;

                // Subtle cool fill rim opposite key light
                vec3 fillDir = normalize(vec3(-L.x, 0.35, -L.z));
                float fill = max(dot(N, fillDir), 0.0) * 0.28;
                vec3 fillLight = vec3(0.22, 0.58, 0.75) * fill;

                // Fresnel edge rim for crisp sci-fi silhouettes
                float rim = pow(1.0 - max(dot(N, V), 0.0), 3.0) * 0.28;
                vec3 rimLight = vec3(0.15, 0.75, 0.95) * rim;

                // Blinn-Phong specular highlight
                float spec = pow(max(dot(N, H), 0.0), 24.0) * uSpecular * ndl;
                vec3 specLight = vec3(0.85, 0.95, 1.0) * spec;

                // Dynamic muzzle flash / explosion point light
                vec3 dyn = vec3(0.0);
                if (uDynLightIntensity > 0.01) {
                    vec3 dVec = uDynLightPos - vWorldPos;
                    float distSq = dot(dVec, dVec) + 2.5;
                    float atten = uDynLightIntensity / distSq;
                    float dNdl = max(dot(N, normalize(dVec)), 0.0);
                    dyn = uDynLightColor * dNdl * atten * 4.5;
                }

                vec3 lit = baseColor * (ambient + keyLight + fillLight + dyn) + specLight + rimLight;
                vec3 finalRgb = mix(lit, uColor * (1.25 + texSample * 0.35), clamp(uEmissive, 0.0, 1.0));

                // Exponential squared atmospheric fog
                float dist = length(uCamPos - vWorldPos);
                float fogFactor = exp(-pow(dist * uFogDensity, 1.75));
                fogFactor = clamp(fogFactor, 0.0, 1.0);
                // Emissive lights cut slightly through the fog
                fogFactor = mix(fogFactor, 1.0, uEmissive * 0.45);

                gl_FragColor = vec4(mix(uFogColor, finalRgb, fogFactor), 1.0);
            }
        """
    }
}

class UnlitShader {
    val programId: Int
    val aPos: Int
    val aUv: Int
    val uMvp: Int
    val uColor: Int
    val uTex: Int
    val uUseTex: Int

    init {
        programId = ShaderCompiler.createProgram(VERTEX_SRC, FRAGMENT_SRC)
        aPos = GLES20.glGetAttribLocation(programId, "aPos")
        aUv = GLES20.glGetAttribLocation(programId, "aUv")
        uMvp = GLES20.glGetUniformLocation(programId, "uMvp")
        uColor = GLES20.glGetUniformLocation(programId, "uColor")
        uTex = GLES20.glGetUniformLocation(programId, "uTex")
        uUseTex = GLES20.glGetUniformLocation(programId, "uUseTex")
    }

    fun release() {
        GLES20.glDeleteProgram(programId)
    }

    companion object {
        private const val VERTEX_SRC = """
            attribute vec3 aPos;
            attribute vec2 aUv;
            uniform mat4 uMvp;
            varying vec2 vUv;
            void main() {
                vUv = aUv;
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT_SRC = """
            precision mediump float;
            varying vec2 vUv;
            uniform vec4 uColor;
            uniform sampler2D uTex;
            uniform float uUseTex;
            void main() {
                vec4 t = mix(vec4(1.0), texture2D(uTex, vUv), uUseTex);
                gl_FragColor = uColor * t;
            }
        """
    }
}

class SkyShader {
    val programId: Int
    val aPos: Int
    val uMvp: Int
    val uTopColor: Int
    val uHorizonColor: Int
    val uAccentColor: Int

    init {
        programId = ShaderCompiler.createProgram(VERTEX_SRC, FRAGMENT_SRC)
        aPos = GLES20.glGetAttribLocation(programId, "aPos")
        uMvp = GLES20.glGetUniformLocation(programId, "uMvp")
        uTopColor = GLES20.glGetUniformLocation(programId, "uTopColor")
        uHorizonColor = GLES20.glGetUniformLocation(programId, "uHorizonColor")
        uAccentColor = GLES20.glGetUniformLocation(programId, "uAccentColor")
    }

    fun release() {
        GLES20.glDeleteProgram(programId)
    }

    companion object {
        private const val VERTEX_SRC = """
            attribute vec3 aPos;
            uniform mat4 uMvp;
            varying vec3 vDir;
            void main() {
                vDir = normalize(aPos);
                gl_Position = uMvp * vec4(aPos, 1.0);
            }
        """

        private const val FRAGMENT_SRC = """
            precision mediump float;
            varying vec3 vDir;
            uniform vec3 uTopColor;
            uniform vec3 uHorizonColor;
            uniform vec3 uAccentColor;
            void main() {
                float h = clamp(vDir.y, 0.0, 1.0);
                vec3 sky = mix(uHorizonColor, uTopColor, pow(h, 0.55));
                // Distant cyber-sunset glow band on horizon
                float band = exp(-abs(vDir.y - 0.08) * 14.0);
                vec3 sunDir = normalize(vec3(0.45, 0.16, -0.88));
                float sunGlow = pow(max(dot(normalize(vDir), sunDir), 0.0), 18.0);
                sky += uAccentColor * (band * 0.18 + sunGlow * 0.45);
                gl_FragColor = vec4(sky, 1.0);
            }
        """
    }
}

object ShaderCompiler {
    private const val TAG = "CyberStrikeGL"

    fun createProgram(vs: String, fs: String): Int {
        val v = compile(GLES20.GL_VERTEX_SHADER, vs)
        val f = compile(GLES20.GL_FRAGMENT_SHADER, fs)
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, v)
        GLES20.glAttachShader(p, f)
        GLES20.glLinkProgram(p)
        val status = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Program link error: ${GLES20.glGetProgramInfoLog(p)}")
        }
        GLES20.glDeleteShader(v)
        GLES20.glDeleteShader(f)
        return p
    }

    private fun compile(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        val status = IntArray(1)
        GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Shader compile error: ${GLES20.glGetShaderInfoLog(s)}")
        }
        return s
    }
}
