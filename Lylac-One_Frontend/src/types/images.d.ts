// Lets the type check read `import picture from "./x.webp"`. next-env.d.ts says the same, but it is not
// in Git: Next.js writes it during a build, and CI checks the types before it builds.
/// <reference types="next/image-types/global" />
