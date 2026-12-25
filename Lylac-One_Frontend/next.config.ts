import type { NextConfig } from 'next';
import { PHASE_PRODUCTION_BUILD } from 'next/constants';
import { checkRequiredEnv } from './src/config/requiredEnv';
import { STATIC_SECURITY_HEADERS } from './src/config/securityHeaders';
import { imageRemotePatterns } from './src/config/imageHosts';

const nextConfig: NextConfig = {
  output: 'standalone',
  // Pictures from the API host and NEXT_PUBLIC_IMAGE_HOSTS are resized and compressed
  // (plan module 7.5, src/config/imageHosts.ts); SmartImage shows any other picture as it is.
  images: {
    remotePatterns: [
      ...imageRemotePatterns(process.env),
      { protocol: 'https', hostname: 'avatars.githubusercontent.com', pathname: '/**' },
    ],
  },
  // Storefront plan R5: page metadata is worked out before the page starts streaming, for every
  // visitor and not only for search engines. A page that finds nothing in its metadata (a draft or
  // switched-off article inside a store) then answers 404; streamed, it answered 200 whenever the
  // store's loading state was sent first, which depended on how fast the API answered.
  htmlLimitedBots: /.*/,
  onDemandEntries: {
    maxInactiveAge: 10000,
    pagesBufferLength: 2,
  },
  // Lylac-One: the Content Security Policy is set per request in src/proxy.ts (plan module 1.4).
  // The API's own CORS settings decide which sites may call it; the storefront sends no CORS headers.
  async headers() {
    return [{ source: "/(.*)", headers: [...STATIC_SECURITY_HEADERS] }];
  },
};

// Lylac-One: a production build must not fall back to localhost (see src/config/requiredEnv.ts).
export default function config(phase: string): NextConfig {
  if (phase === PHASE_PRODUCTION_BUILD) {
    checkRequiredEnv();
  }
  return nextConfig;
}
