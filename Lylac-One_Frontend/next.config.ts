import type { NextConfig } from 'next';
import { PHASE_PRODUCTION_BUILD } from 'next/constants';
import { checkRequiredEnv } from './src/config/requiredEnv';
import { STATIC_SECURITY_HEADERS } from './src/config/securityHeaders';

const nextConfig: NextConfig = {
  output: 'standalone',
  images: {
    unoptimized: true,
    remotePatterns: [
      { protocol: 'https', hostname: 'avatars.githubusercontent.com', pathname: '/**' },
    ],
  },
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
