import { createContext, useContext } from 'react'
import type { TokenPair } from '../api/client'
export type AuthState = { authenticated: boolean; ready: boolean; accept: (pair: TokenPair) => void; logout: () => Promise<void> }
export const AuthContext = createContext<AuthState | null>(null)
export function useAuth() { const value = useContext(AuthContext); if (!value) throw new Error('AuthProvider is missing'); return value }
