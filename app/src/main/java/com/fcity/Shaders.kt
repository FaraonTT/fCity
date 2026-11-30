package com.fcity

object Shaders {
    const val VERTEX = """
attribute vec3 aPos;
attribute vec3 aNormal;
attribute vec3 aColor;
uniform mat4 uMatrix;
uniform vec3 uEye;
uniform vec3 uFog;
uniform vec2 uFogRange;
varying vec3 vColor;
void main() {
    vec3 sun = normalize(vec3(0.45, 0.85, 0.3));
    float light = 0.56 + 0.5 * max(dot(aNormal, sun), 0.0) + 0.08 * aNormal.z;
    float fog = clamp((distance(aPos, uEye) - uFogRange.x) / (uFogRange.y - uFogRange.x), 0.0, 1.0);
    vColor = mix(aColor * light, uFog, fog);
    gl_Position = uMatrix * vec4(aPos, 1.0);
}
"""
    const val FRAGMENT = """
precision mediump float;
varying vec3 vColor;
uniform float uAlpha;
void main() {
    gl_FragColor = vec4(vColor, uAlpha);
}
"""
}
