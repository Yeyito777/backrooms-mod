#version 330
#extension GL_ARB_separate_shader_objects : require

// Stopped Clock: the world drained of colour, a little cold, darker toward the edges.
uniform sampler2D InSampler;

layout(location = 0) in vec2 texCoord;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform StoppedConfig {
    float Amount;
};

layout(location = 0) out vec4 fragColor;

void main() {
    vec3 c = texture(InSampler, texCoord).rgb;
    float luma = dot(c, vec3(0.299, 0.587, 0.114));
    vec3 cold = vec3(luma) * vec3(0.95, 0.99, 1.06);
    vec3 outColor = mix(c, cold, 0.88 * Amount);
    vec2 d = (texCoord - 0.5) * vec2(1.0, 0.75);
    float edge = smoothstep(0.22, 0.62, length(d));
    outColor *= 1.0 - Amount * 0.38 * edge;
    fragColor = vec4(outColor, 1.0);
}
