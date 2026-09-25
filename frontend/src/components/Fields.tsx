import type { InputHTMLAttributes } from 'react'
export function Field({ label, ...props }: InputHTMLAttributes<HTMLInputElement> & { label: string }) { return <label className="field"><span>{label}</span><input {...props} /></label> }
export function Notice({ children, error = false }: { children: React.ReactNode; error?: boolean }) { return <p role={error ? 'alert' : 'status'} className={`notice ${error ? 'error' : ''}`}>{children}</p> }
