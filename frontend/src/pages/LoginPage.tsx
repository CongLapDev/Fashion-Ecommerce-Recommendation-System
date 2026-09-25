import { useCallback, useEffect, useRef, useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { api, type TokenPair } from '../api/client'
import { useAuth } from '../auth/auth-context'
import { AuthShell } from '../components/AuthShell'
import { Field, Notice } from '../components/Fields'
import { getErrorMessage } from '../utils/errors.js'

declare global { interface Window { google?: { accounts: { id: { initialize: (o: object) => void; renderButton: (e: HTMLElement, o: object) => void } } } } }
export function LoginPage(){
 const [error,setError]=useState('');const [busy,setBusy]=useState(false);const googleRef=useRef<HTMLDivElement>(null);const auth=useAuth();const navigate=useNavigate()
 const finish=useCallback(async(pair:TokenPair)=>{auth.accept(pair);navigate('/account/profile')},[auth,navigate])
 async function submit(e:FormEvent<HTMLFormElement>){e.preventDefault();setBusy(true);setError('');const data=new FormData(e.currentTarget);try{await finish(await api('/v1/auth/login',{method:'POST',body:JSON.stringify({email:data.get('email'),password:data.get('password')})}))}catch(x){setError(getErrorMessage(x))}finally{setBusy(false)}}
 useEffect(()=>{const clientId=import.meta.env.VITE_GOOGLE_CLIENT_ID;if(!clientId)return;const render=()=>{if(!window.google||!googleRef.current)return;window.google.accounts.id.initialize({client_id:clientId,callback:async({credential}:{credential:string})=>{try{await finish(await api('/v1/auth/google',{method:'POST',body:JSON.stringify({credential})}))}catch(x){setError(getErrorMessage(x))}}});window.google.accounts.id.renderButton(googleRef.current,{theme:'outline',size:'large',width:360})};const script=document.createElement('script');script.src='https://accounts.google.com/gsi/client';script.async=true;script.onload=render;document.head.appendChild(script);return()=>script.remove()},[finish])
 return <AuthShell eyebrow="Chào mừng trở lại" title="Đăng nhập" footer={<p>Chưa có tài khoản? <Link to="/register">Tạo tài khoản</Link></p>}><form onSubmit={submit}><Field label="Email" name="email" type="email" autoComplete="email" required/><Field label="Mật khẩu" name="password" type="password" autoComplete="current-password" required/><div className="form-row"><Link to="/resend-verification">Gửi lại xác minh</Link><Link to="/forgot-password">Quên mật khẩu?</Link></div>{error&&<Notice error>{error}</Notice>}<button className="primary" disabled={busy}>{busy?'Đang đăng nhập…':'Đăng nhập'}</button><div className="divider"><span>hoặc</span></div><div ref={googleRef} className="google-slot"/></form></AuthShell>
}
