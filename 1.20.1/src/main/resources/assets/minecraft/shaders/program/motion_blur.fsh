#version 150

uniform sampler2D DiffuseSampler;
uniform float M0, M1, M2, M3, M4, M5, M6, M7, M8;
uniform float TanX, TanY, Blur, MaxLen, Samples;

in vec2 texCoord;
out vec4 fragColor;

void main() {
    // rotation of the camera since the last frame
    mat3 D = mat3(M0, M1, M2, M3, M4, M5, M6, M7, M8);

    // direction of this pixel in camera space (x = left, y = up, z = forward)
    vec2 ndc = texCoord * 2.0 - 1.0;
    vec3 dir = normalize(vec3(-ndc.x * TanX, ndc.y * TanY, 1.0));

    // where that same direction was on screen last frame
    vec3 p = D * dir;
    vec2 v = vec2(0.0);
    if (p.z > 0.05) {
        vec2 prevNdc = vec2(-(p.x / p.z) / TanX, (p.y / p.z) / TanY);
        v = (prevNdc - ndc) * 0.5;
    }
    v *= Blur;
    float len = length(v);
    if (len > MaxLen) v *= MaxLen / len;

    // per pixel noise hides banding between samples
    float n = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453);

    vec3 sum = vec3(0.0);
    float count = 0.0;
    for (int i = 0; i < 32; i++) {
        if (float(i) >= Samples) break;
        float t = (float(i) + n) / Samples - 0.5;
        sum += texture(DiffuseSampler, clamp(texCoord + v * t, vec2(0.001), vec2(0.999))).rgb;
        count += 1.0;
    }
    fragColor = vec4(sum / count, 1.0);
}
