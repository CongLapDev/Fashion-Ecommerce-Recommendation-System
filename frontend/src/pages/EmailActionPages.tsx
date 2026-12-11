import { useEffect,useRef,useState,type FormEvent } from 'react';import { Link,useSearchParams } from 'react-router-dom';import { api,ApiError } from '../api/client';import { AuthShell } from '../components/AuthShell';import { Field,Notice } from '../components/Fields';import { getErrorMessage } from '../utils/errors.js';
const PASSWORD_RESET_COOLDOWN_SECONDS=5*60;const VERIFICATION_COOLDOWN_SECONDS=60;
function EmailForm({kind}:{kind:'resend'|'forgot'}){const [message,setMessage]=useState('');const [error,setError]=useState('');const [busy,setBusy]=useState(false);const [cooldown,setCooldown]=useState(0);const forgot=kind==='forgot';useEffect(()=>{if(cooldown<=0)return;const timer=window.setTimeout(()=>setCooldown(value=>value-1),1000);return()=>window.clearTimeout(timer)},[cooldown]);async function submit(e:FormEvent<HTMLFormElement>){e.preventDefault();if(busy||cooldown>0)return;setBusy(true);setMessage('');setError('');const d=new FormData(e.currentTarget);try{await api(`/v1/auth/${forgot?'forgot-password':'resend-verification'}`,{method:'POST',body:JSON.stringify({email:d.get('email')})});setMessage('Nếu tài khoản đủ điều kiện, email hướng dẫn đã được gửi.');setCooldown(forgot?PASSWORD_RESET_COOLDOWN_SECONDS:VERIFICATION_COOLDOWN_SECONDS)}catch(x){setError(getErrorMessage(x))}finally{setBusy(false)}}const wait=`${String(Math.floor(cooldown/60)).padStart(2,'0')}:${String(cooldown%60).padStart(2,'0')}`;const buttonLabel=busy?'Đang gửi…':cooldown>0?`Gửi lại sau ${wait}`:'Gửi email';return <AuthShell eyebrow="Bảo mật tài khoản" title={forgot?'Khôi phục mật khẩu':'Gửi lại email xác minh'} footer={<Link to="/login">Quay lại đăng nhập</Link>}><form onSubmit={submit}><p className="muted">Nhập email đã dùng khi đăng ký.</p><Field label="Email" name="email" type="email" required/>{message&&<Notice>{message}</Notice>}{error&&<Notice error>{error}</Notice>}<button className="primary" disabled={busy||cooldown>0}>{buttonLabel}</button></form></AuthShell>}
export const ResendPage=()=> <EmailForm kind="resend"/>;export const ForgotPage=()=> <EmailForm kind="forgot"/>;
export function VerifyEmailPage() {
  const [q] = useSearchParams();
  const [completed, setCompleted] = useState(false);
  const [busy, setBusy] = useState(false);
  const [invalidToken, setInvalidToken] = useState(false);
  const [error, setError] = useState('');
  const requestLocked = useRef(false);
  async function verify() {
    if (requestLocked.current || completed || invalidToken) return;
    const token = q.get('token');
    if (!token) {
      setInvalidToken(true);
      setError('Liên kết thiếu mã xác minh. Hãy yêu cầu email xác minh mới.');
      return;
    }
    requestLocked.current = true;
    setBusy(true);
    setError('');
    try {
      await api('/v1/auth/verify-email', { method: 'POST', body: JSON.stringify({ token }) });
      setCompleted(true);
    } catch (x) {
      if (x instanceof ApiError && x.code === 'INVALID_OR_EXPIRED_TOKEN') {
        setInvalidToken(true);
        setError('Không thể dùng liên kết này để xác minh. Nếu bạn đã xác minh email, hãy đăng nhập; nếu chưa, hãy yêu cầu email xác minh mới.');
      } else {
        requestLocked.current = false;
        setError(getErrorMessage(x));
      }
    } finally {
      setBusy(false);
    }
  }
  return <AuthShell eyebrow="Xác minh email" title="Xác nhận địa chỉ email" footer={<Link to="/login">Đến trang đăng nhập</Link>}>
    {completed ? <>
      <Notice>Email đã được xác minh. Bạn có thể đăng nhập.</Notice>
      <Link className="primary link-button" to="/login">Quay về trang đăng nhập</Link>
    </> : <>
      {!invalidToken && <p className="muted">Để bảo vệ tài khoản, chúng tôi chỉ xác minh sau khi bạn chủ động bấm nút bên dưới.</p>}
      {error && <Notice error>{error}</Notice>}
      {invalidToken ? <Link className="primary link-button" to="/resend-verification">Gửi lại email xác minh</Link>
        : <button className="primary" disabled={busy} onClick={() => void verify()}>{busy ? 'Đang xác minh…' : 'Xác minh email'}</button>}
    </>}
  </AuthShell>;
}
export function ResetPasswordPage(){const [q]=useSearchParams();const [message,setMessage]=useState('');const [error,setError]=useState('');const [busy,setBusy]=useState(false);const [completed,setCompleted]=useState(false);const [invalidToken,setInvalidToken]=useState(false);const requestLocked=useRef(false);async function submit(e:FormEvent<HTMLFormElement>){e.preventDefault();if(requestLocked.current||completed||invalidToken)return;const token=q.get('token');if(!token){requestLocked.current=true;setInvalidToken(true);setError('Liên kết đặt lại mật khẩu không hợp lệ.');return}requestLocked.current=true;setBusy(true);setMessage('');setError('');const d=new FormData(e.currentTarget);try{await api('/v1/auth/reset-password',{method:'POST',body:JSON.stringify({token,newPassword:d.get('password')})});setCompleted(true);setMessage('Mật khẩu đã được đặt lại thành công.')}catch(x){if(x instanceof ApiError&&x.code==='INVALID_OR_EXPIRED_TOKEN'){setInvalidToken(true);setError(getErrorMessage(x))}else{requestLocked.current=false;setError(getErrorMessage(x))}}finally{setBusy(false)}}const buttonLabel=busy?'Đang lưu…':'Lưu mật khẩu mới';return <AuthShell eyebrow="Bảo mật tài khoản" title="Đặt mật khẩu mới" footer={<Link to="/login">Quay lại đăng nhập</Link>}>{invalidToken?<><Notice error>{error}</Notice><Link className="primary link-button" to="/forgot-password">Gửi liên kết mới</Link></>:completed?<><Notice>{message}</Notice><Link className="primary link-button" to="/login">Đăng nhập ngay</Link></>:<form onSubmit={submit}><Field label="Mật khẩu mới" name="password" type="password" minLength={8} required disabled={busy}/>{error&&<Notice error>{error}</Notice>}<button className="primary" disabled={busy}>{buttonLabel}</button></form>}</AuthShell>}
