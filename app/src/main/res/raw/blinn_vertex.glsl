// Blinn-Phong vertex shader: transform the vertex to clip space and hand the
// fragment shader everything it needs to light the surface in world space.
attribute vec4 aPosition;   // vertex position (local space)
attribute vec3 aNormal;     // vertex normal   (local space)

uniform mat4 uMVP;          // projection * view * model  -> clip space
uniform mat4 uModel;        // model -> world space
uniform mat3 uNormalMatrix; // inverse-transpose of model 3x3, for correct normals

varying vec3 vWorldPos;     // surface point in world space
varying vec3 vNormal;       // surface normal in world space

void main() {
    gl_Position = uMVP * aPosition;
    vWorldPos = vec3(uModel * aPosition);
    vNormal = normalize(uNormalMatrix * aNormal);
}
