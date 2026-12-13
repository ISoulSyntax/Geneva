#version 150

#moj_import <fog.glsl>

uniform sampler2D Sampler0;
uniform vec4 ColorModulator;
uniform float FogStart;
uniform float FogEnd;
uniform vec4 FogColor;

in float vertexDistance;
in vec2 texCoord0;
in vec4 vertexColor;
out vec4 fragColor;

void main() {
    vec4 mist = texture(Sampler0, texCoord0) * vertexColor * ColorModulator;
    // Keep the entire soft alpha gradient; discard only genuinely empty pixels.
    if (mist.a <= 0.001) discard;
    fragColor = linear_fog(mist, vertexDistance, FogStart, FogEnd, FogColor);
}
