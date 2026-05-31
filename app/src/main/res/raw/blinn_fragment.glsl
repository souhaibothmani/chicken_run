// Blinn-Phong fragment shader.
// color = ambient + diffuse + specular, all modulated by the object's material.
precision mediump float;

varying vec3 vWorldPos;
varying vec3 vNormal;

uniform vec3 uLightPos;        // light position in world space
uniform vec3 uViewPos;         // camera position in world space
uniform vec3 uLightColor;      // light colour / intensity
uniform vec3 uObjectColor;     // material base colour

uniform float uAmbientStrength;   // ambient term
uniform float uSpecularStrength;  // specular term
uniform float uShininess;         // specular exponent (higher = tighter highlight)

void main() {
    vec3 N = normalize(vNormal);
    vec3 L = normalize(uLightPos - vWorldPos);   // surface -> light
    vec3 V = normalize(uViewPos - vWorldPos);    // surface -> camera
    vec3 H = normalize(L + V);                    // Blinn halfway vector

    // ambient: constant base light so unlit faces aren't pure black
    vec3 ambient = uAmbientStrength * uLightColor;

    // diffuse: Lambert, N . L
    float diff = max(dot(N, L), 0.0);
    vec3 diffuse = diff * uLightColor;

    // specular: Blinn-Phong, (N . H)^shininess
    float spec = pow(max(dot(N, H), 0.0), uShininess);
    vec3 specular = uSpecularStrength * spec * uLightColor;

    vec3 color = (ambient + diffuse + specular) * uObjectColor;
    gl_FragColor = vec4(color, 1.0);
}
