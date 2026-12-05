import { useState } from 'react';
import { zodResolver } from '@hookform/resolvers/zod';
import { useForm } from 'react-hook-form';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { ArrowRight, LoaderCircle } from 'lucide-react';
import { useAppDispatch, useAppSelector } from '../app/hooks';
import { clearIdentity, setIdentity, setRoles } from '../features/auth/authSlice';
import { authService } from '../services/authService';
import { googleAuthorizationUrl } from '../services/apiClients';
import { loginSchema, registerSchema, type LoginValues, type RegisterValues } from '../schemas/authSchemas';
import type { ApiError } from '../types/api';
import { rolesFromToken } from '../utils/auth';
import axios from 'axios';

function displayError(error: unknown) {
  if (axios.isAxiosError<ApiError | string>(error)) {
    const data=error.response?.data;
    if(typeof data==='string'&&data)return data;
    if(data&&typeof data==='object')return data.message||Object.values(data.messages||{}).join(', ')||'Check the fields and try again.';
  }
  return 'Check the fields and try again.';
}

export default function AuthPage() {
  const dispatch=useAppDispatch(); const navigate=useNavigate(); const location=useLocation(); const signedIn=useAppSelector((s)=>s.auth.authenticated);
  const [register,setRegister]=useState(false); const [notice,setNotice]=useState(typeof location.state?.notice==='string'?location.state.notice:''); const [busy,setBusy]=useState(false);
  const loginForm=useForm<LoginValues>({resolver:zodResolver(loginSchema),defaultValues:{email:'',password:''}});
  const registerForm=useForm<RegisterValues>({resolver:zodResolver(registerSchema),defaultValues:{firstName:'',lastName:'',email:'',password:'',phone:''}});
  if(signedIn)return <Navigate to="/account" replace/>;
  const login=async(values:LoginValues)=>{setBusy(true);setNotice('');try{const tokens=await authService.login(values);localStorage.setItem('shopsphere.accessToken',tokens.accessToken);localStorage.setItem('shopsphere.refreshToken',tokens.refreshToken);dispatch(setRoles(rolesFromToken()));try{const user=await authService.me();dispatch(setIdentity({user,roles:rolesFromToken()}));navigate('/account');}catch(error){setNotice(`Signed in, but your profile could not be loaded. ${displayError(error)}`);navigate('/account');}}catch(error){localStorage.removeItem('shopsphere.accessToken');localStorage.removeItem('shopsphere.refreshToken');dispatch(clearIdentity());setNotice(displayError(error));}finally{setBusy(false);}};
  const submitRegister=async(values:RegisterValues)=>{setBusy(true);setNotice('');try{await authService.register({firstName:values.firstName,lastName:values.lastName,email:values.email,password:values.password,...(values.phone?{phone:values.phone}:{})});setNotice('Your account is ready. Sign in to continue.');setRegister(false);loginForm.setValue('email',values.email);}catch(error){setNotice(displayError(error));}finally{setBusy(false);}};
  return <main className="auth-page"><Link className="brand" to="/"><span className="brand-mark">s</span>shopsphere<span className="brand-dot">.</span></Link><section className="auth-modal auth-route"><div className="eyebrow muted">A GOOD PLACE TO START <span className="tiny-spark">✳</span></div><h1>{register?<>Let's get <em>started.</em></>:<>Welcome <em>back.</em></>}</h1><p>{register?'Make a little space for good things.':'Sign in to keep your finds close.'}</p>{notice&&<div role="status" className="auth-notice">{notice}</div>}
    {register?<form onSubmit={registerForm.handleSubmit(submitRegister)}><div className="name-fields"><input placeholder="First name" autoComplete="given-name" {...registerForm.register('firstName')}/><input placeholder="Last name" autoComplete="family-name" {...registerForm.register('lastName')}/></div><input type="email" placeholder="Email address" autoComplete="email" {...registerForm.register('email')}/><input type="password" placeholder="Password (8 characters minimum)" autoComplete="new-password" {...registerForm.register('password')}/><input type="tel" maxLength={15} placeholder="Phone (optional)" autoComplete="tel" {...registerForm.register('phone')}/><p className="field-error">{registerForm.formState.errors.firstName?.message||registerForm.formState.errors.lastName?.message||registerForm.formState.errors.email?.message||registerForm.formState.errors.password?.message||registerForm.formState.errors.phone?.message}</p><button className="dark-button auth-submit" disabled={busy}>{busy?<LoaderCircle className="spin"/>:'Create account'} <ArrowRight size={16}/></button></form>:<form onSubmit={loginForm.handleSubmit(login)}><input type="email" placeholder="Email address" autoComplete="email" {...loginForm.register('email')}/><input type="password" placeholder="Password (8 characters minimum)" autoComplete="current-password" {...loginForm.register('password')}/><p className="field-error">{loginForm.formState.errors.email?.message||loginForm.formState.errors.password?.message}</p><button className="dark-button auth-submit" disabled={busy}>{busy?<LoaderCircle className="spin"/>:'Sign in'} <ArrowRight size={16}/></button></form>}
    <div className="auth-switch">{register?'Already have an account?':'New around here?'} <button onClick={()=>{setRegister(!register);setNotice('');}}>{register?'Sign in':'Create an account'}</button></div><div className="auth-separator"><span/> or <span/></div><button className="google-btn" onClick={()=>window.open(googleAuthorizationUrl,'shopsphere-google-login','popup,width=520,height=700')}><span className="google-g">G</span> Continue with Google</button><small className="oauth-note">Google callback currently returns token JSON without a frontend redirect or postMessage. The app cannot capture those tokens automatically.</small></section></main>;
}
