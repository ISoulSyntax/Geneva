#version 150
in vec3 Position;
in vec2 UV0;
in vec4 Color;
uniform mat4 UvViewMat;
uniform mat4 UvProjectionMat;
out vec2 texCoord;
out vec4 lightColor;
void main() {
    gl_Position = UvProjectionMat * UvViewMat * vec4(Position, 1.0);
    texCoord = UV0;
    lightColor = Color;
}
