#version 150
uniform sampler2D DiffuseSampler;
uniform sampler2D DepthSampler;
uniform vec2 OutSize;
uniform float HeatTime;
uniform vec4 Heat0, Heat1, Heat2, Heat3, Heat4, Heat5, Heat6, Heat7;
in vec2 texCoord;
out vec4 fragColor;

float plume(vec4 source, float depth) {
    if(source.w <= 0.0 || depth + 0.00015 < source.z) return 0.0;
    vec2 delta = texCoord - source.xy;
    delta.x *= OutSize.x / OutSize.y;
    return 1.0 - smoothstep(source.w * 0.15, source.w, length(delta));
}
void main() {
    float depth = texture(DepthSampler, texCoord).r;
    float mask = clamp(plume(Heat0,depth)+plume(Heat1,depth)+plume(Heat2,depth)+plume(Heat3,depth)
        +plume(Heat4,depth)+plume(Heat5,depth)+plume(Heat6,depth)+plume(Heat7,depth),0.0,1.0);
    vec2 wave = vec2(sin(texCoord.y * 185.0 - HeatTime * 8.0 + sin(texCoord.x * 91.0)),
                     cos(texCoord.x * 137.0 + HeatTime * 5.0)) * vec2(1.7,0.9);
    vec2 offset = wave * mask / OutSize;
    // Refraction only, not a transparent smoke quad or a full-screen camera wobble.
    fragColor = vec4(texture(DiffuseSampler, clamp(texCoord + offset,vec2(0.001),vec2(0.999))).rgb,1.0);
}
