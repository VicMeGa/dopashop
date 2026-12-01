import { apiUrl } from './base'

const BASE = '/api/auth'

export async function register(email, password, fullName) {
  const res = await fetch(apiUrl(`${BASE}/register`), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email, password, fullName }),
  })
  if (!res.ok) {
    const err = await res.json().catch(() => ({}))
    throw new Error(err.message || err.error || 'No se pudo completar el registro')
  }
  return res.json()
}

export async function login(email, password) {
  const res = await fetch(apiUrl(`${BASE}/login`), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email, password }),
  })
  if (!res.ok) {
    const err = await res.json().catch(() => ({}))
    throw new Error(err.message || err.error || 'No se pudo iniciar sesión')
  }
  return res.json()
}

export async function refresh(refreshToken) {
  const res = await fetch(apiUrl(`${BASE}/refresh`), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ refreshToken }),
  })
  if (!res.ok) return null
  return res.json()
}

export async function logout(refreshToken) {
  await fetch(apiUrl(`${BASE}/logout`), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ refreshToken }),
  })
}
