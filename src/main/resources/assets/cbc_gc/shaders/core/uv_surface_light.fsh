#version 150
uniform sampler2D Sampler0;
in vec2 texCoord;
in vec4 lightColor;
out vec4 fragColor;
void main() {
    vec4 albedo = texture(Sampler0, texCoord);
    if (albedo.a < 0.1) discard;
    fragColor = vec4(albedo.rgb * lightColor.rgb, albedo.a * lightColor.a);
}
