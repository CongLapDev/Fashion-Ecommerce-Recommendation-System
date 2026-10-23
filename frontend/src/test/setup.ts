import '@testing-library/jest-dom/vitest'
import { vi } from 'vitest'

// Password-login tests must not load the external Google GIS SDK from local .env.
// GIS-specific tests can explicitly stub a client ID and the SDK at their boundary.
vi.stubEnv('VITE_GOOGLE_CLIENT_ID', '')
