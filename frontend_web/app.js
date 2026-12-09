import { api, apiBase, mxn } from './api.js';

const app = document.querySelector('#app');
const toastEl = document.querySelector('#toast');
const state = {
  page: 'inicio', token: sessionStorage.getItem('gpago-token'), profile: null,
  client: null, accounts: [], simAccounts: [], simBalances: {}, products: [],
  otp: null, conflict: null, postalOptions: [], occupations: [], searchClients: [], searchUsers: [],
  history: [], payment: null, ticket: null, adminTab: 'clientes', profileTab: 'datos', selectedFundingAccountId: '',
  allClients: [], allUsers: [], clientQuery: '', userQuery: '', adminLoading: false, adminLoaded: false,
  clientStatus: 'all', clientSort: 'name-asc', clientPage: 1, clientPageSize: 10,
  userRoleFilter: 'all', userSort: 'name-asc', userPage: 1, userPageSize: 10,
};

const esc = value => String(value ?? '').replace(/[&<>"']/g, char => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[char]));
const initials = () => (state.client?.nombre || state.profile?.correo || 'G').slice(0, 1).toUpperCase();
const isExec = () => state.profile?.rol === 'EJECUTIVO';
const has = perm => Boolean(state.profile?.[perm]);
const attr = value => esc(value).replace(/\n/g, ' ');
const icon = (name, className = '') => `<i class="bi bi-${name}${className ? ` ${className}` : ''}" aria-hidden="true"></i>`;
const entidadesNacimiento = ['Aguascalientes','Baja California','Baja California Sur','Campeche','Coahuila','Colima','Chiapas','Chihuahua','Ciudad de México','Durango','Guanajuato','Guerrero','Hidalgo','Jalisco','Estado de México','Michoacán','Morelos','Nayarit','Nuevo León','Oaxaca','Puebla','Querétaro','Quintana Roo','San Luis Potosí','Sinaloa','Sonora','Tabasco','Tamaulipas','Tlaxcala','Veracruz','Yucatán','Zacatecas','Nacido en el extranjero'].map((descripcion,i)=>({id:descripcion,descripcion}));

function toast(message, kind = 'ok') {
  toastEl.textContent = message;
  toastEl.className = `toast show ${kind}`;
  clearTimeout(toastEl._timer);
  toastEl._timer = setTimeout(() => { toastEl.className = 'toast'; }, 4400);
}

function field(name, label, type = 'text', value = '', required = false, help = '') {
  const rules={
    nombre:{max:50,pattern:"[A-Za-zÀ-ÖØ-öø-ÿÑñ][A-Za-zÀ-ÖØ-öø-ÿÑñ .'-]*",filter:'person',auto:'name'},segundoNombre:{max:50,pattern:"[A-Za-zÀ-ÖØ-öø-ÿÑñ][A-Za-zÀ-ÖØ-öø-ÿÑñ .'-]*",filter:'person',auto:'name'},
    apellidoPaterno:{max:50,pattern:"[A-Za-zÀ-ÖØ-öø-ÿÑñ][A-Za-zÀ-ÖØ-öø-ÿÑñ .'-]*",filter:'person',auto:'family-name'},apellidoMaterno:{max:50,pattern:"[A-Za-zÀ-ÖØ-öø-ÿÑñ][A-Za-zÀ-ÖØ-öø-ÿÑñ .'-]*",filter:'person',auto:'family-name'},
    telefonoMovil:{max:10,inputmode:'numeric',pattern:'[0-9]{10}',numeric:'integer',auto:'tel-national'},telefonoAlternativo:{max:10,inputmode:'numeric',pattern:'[0-9]{10}',numeric:'integer',auto:'tel-national'},
    codigoPostal:{max:5,inputmode:'numeric',pattern:'[0-9]{5}',numeric:'integer'},curp:{min:18,max:18,pattern:'[A-Za-z0-9]{18}',auto:'off'},rfc:{min:12,max:13,pattern:'[A-Za-zÑñ&]{3,4}[0-9]{6}[A-Za-z0-9]{3}',auto:'off'},
    empresa:{max:100,pattern:"[A-Za-zÀ-ÖØ-öø-ÿÑñ0-9 .,'&()/-]+",filter:'company'},calle:{min:2,max:150},numeroExterior:{max:20,pattern:"[A-Za-zÀ-ÖØ-öø-ÿÑñ0-9 .#/-]+"},numeroInterior:{max:20,pattern:"[A-Za-zÀ-ÖØ-öø-ÿÑñ0-9 .#/-]+"},
    ingresoMensual:{max:13,inputmode:'decimal',pattern:'[0-9]{1,10}(\\.[0-9]{1,2})?',numeric:'decimal'},monto:{max:13,inputmode:'decimal',pattern:'[0-9]{1,10}(\\.[0-9]{1,2})?',numeric:'decimal'},
    rawPassword:{min:6,max:72},passwordNueva:{min:8,max:72,pattern:'(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9])(?=.*[^A-Za-z0-9])\\S+'},nuevaPassword:{min:8,max:72,pattern:'(?=.*[a-z])(?=.*[A-Z])(?=.*[0-9])(?=.*[@$!%*?&])[A-Za-z0-9@$!%*?&]+'},correo:{max:254},token:{max:200},
  }[name]||{};
  const isAmount=name==='ingresoMensual'||name==='monto';
  const inputType=isAmount?'text':type;
  const attrs=[required?'required':'',rules.min?`minlength="${rules.min}"`:'',rules.max?`maxlength="${rules.max}"`:'',rules.pattern?`pattern="${esc(rules.pattern)}"`:'',rules.inputmode?`inputmode="${rules.inputmode}"`:'',rules.numeric?`data-numeric="${rules.numeric}"`:'',rules.filter?`data-filter="${rules.filter}"`:'',isAmount?'data-amount-input inputmode="decimal"':''].filter(Boolean).join(' ');
  const input=`<input name="${esc(name)}" type="${esc(inputType)}" value="${attr(value)}" ${attrs} autocomplete="${type === 'password' ? 'new-password' : rules.auto||'off'}" ${isAmount?'placeholder="0.00"':''}>`;
  const control=type==='password'?`<span class="password-control">${input}<button class="password-toggle" type="button" data-toggle-password aria-label="Mostrar contraseña" aria-pressed="false">${icon('eye')}</button></span>`:isAmount?`<span class="money-control"><span class="money-prefix" aria-hidden="true">$</span>${input}</span>`:input;
  return `<label class="field"><span>${esc(label)}</span>${control}${help ? `<small>${esc(help)}</small>` : ''}</label>`;
}

function select(name, label, options, required = true) {
  return `<label class="field"><span>${esc(label)}</span><select name="${esc(name)}" ${required ? 'required' : ''}><option value="">Selecciona una opción</option>${options.map(o => `<option value="${esc(o.id)}">${esc(o.descripcion)}</option>`).join('')}</select></label>`;
}

function catalogSelect(name,label,options,valueKey='id',selected=''){
  return `<label class="field"><span>${esc(label)}</span><select name="${esc(name)}" required><option value="">Selecciona una opción</option>${options.map(o=>{const value=o[valueKey];return `<option value="${esc(value)}" ${String(value)===String(selected)?'selected':''}>${esc(o.descripcion)}</option>`;}).join('')}</select></label>`;
}

const entidadCurp = {'Aguascalientes':'AS','Baja California':'BC','Baja California Sur':'BS','Campeche':'CC','Coahuila':'CL','Colima':'CM','Chiapas':'CS','Chihuahua':'CH','Ciudad de México':'DF','Durango':'DG','Guanajuato':'GT','Guerrero':'GR','Hidalgo':'HG','Jalisco':'JC','Estado de México':'MC','Michoacán':'MN','Morelos':'MS','Nayarit':'NT','Nuevo León':'NL','Oaxaca':'OC','Puebla':'PL','Querétaro':'QT','Quintana Roo':'QR','San Luis Potosí':'SP','Sinaloa':'SL','Sonora':'SR','Tabasco':'TC','Tamaulipas':'TS','Tlaxcala':'TL','Veracruz':'VZ','Yucatán':'YN','Zacatecas':'ZS','Nacido en el extranjero':'NE'};
function claveNombre(value='',curp=false) { let result=value.normalize('NFD').replace(/[\u0300-\u036f]/g,'').toUpperCase();if(curp)result=result.replace(/Ñ/g,'X');return result.replace(curp?/[^A-Z]/g:/[^A-ZÑ&]/g,'').replace(/^(DE|DEL|LA|LAS|LOS|MC|VAN|VON)/,''); }
function sugerenciasClaves(form) {
  const v=Object.fromEntries(new FormData(form).entries());
  const nombres=String(v.nombre||'').trim().split(/\s+/).filter(Boolean);
  const givenName=nombres.length>1 && /^(MARIA|JOSE)$/i.test(claveNombre(nombres[0])) ? nombres.slice(1).join(' ') : nombres[0]||'';
  const apellido=claveNombre(v.apellidoPaterno,true), materno=claveNombre(v.apellidoMaterno,true), given=claveNombre(givenName,true);
  const apellidoRfc=claveNombre(v.apellidoPaterno), maternoRfc=claveNombre(v.apellidoMaterno), givenRfc=claveNombre(givenName);
  const fecha=String(v.fechaNacimiento||'').replace(/-/g,'');
  const vowel=(s)=>s.slice(1).match(/[AEIOU]/)?.[0]||'X';
  const consonant=(s)=>s.slice(1).match(/[BCDFGHJKLMNPQRSTVWXYZ]/)?.[0]||'X';
  const sexo=form.querySelector('[name="sexoId"] option:checked')?.textContent||'';
  const genero=/mujer|femenino/i.test(sexo)?'M':/hombre|masculino/i.test(sexo)?'H':'';
  const estado=entidadCurp[v.entidadNacimiento]||'';
  const curp=[apellido[0]||'',vowel(apellido),materno[0]||'X',given[0]||'',fecha.slice(2),genero,estado,consonant(apellido),consonant(materno),consonant(given)].join('');
  const rfc=[apellidoRfc[0]||'',vowel(apellidoRfc),maternoRfc[0]||'X',givenRfc[0]||'',fecha.slice(2)].join('');
  return {curp:curp.length===16?curp:'',rfc:rfc.length===10?rfc:''};
}
function syncClaveInputs(form) {
  const bases=sugerenciasClaves(form);
  for(const [key,base] of Object.entries(bases)){
    const input=form.querySelector(`[name="${key}"]`), previous=form.dataset[`${key}Base`]||'', edited=form.dataset[`${key}Edited`]==='true';
    if(input&&base&&!edited&&(!input.value||input.value===previous))input.value=base;
    form.dataset[`${key}Base`]=base;
  }
}

function shell(content) {
  const nav = [
    ['inicio', 'grid-1x2', 'Resumen'], ['pagar', 'receipt', 'Pagar servicio'], ['historial', 'clock-history', 'Actividad'], ['perfil', 'person', 'Mi perfil'],
    ...(isExec() ? [['gestion', 'people', 'Gestión']] : []),
  ];
  return `<div class="app-shell">
    <aside class="sidebar">
      <a class="brand" href="#inicio" data-page="inicio"><span class="brand-mark">G<span>·</span></span><span>gpago<small>CUENTA DIGITAL</small></span></a>
      <p class="nav-caption">TU ESPACIO</p>
      <nav>${nav.map(([id, glyph, label]) => `<button class="nav-link ${state.page === id ? 'active' : ''}" data-page="${id}">${icon(glyph, 'nav-icon')}${label}</button>`).join('')}</nav>
      <div class="sidebar-bottom"><div class="sim-note"><span class="pulse"></span><span><b>Tu espacio</b><small>Servicios y cuenta</small></span></div><button class="nav-link" data-action="logout">${icon('box-arrow-right', 'nav-icon')}Cerrar sesión</button></div>
    </aside>
    <main class="main-area"><header class="topbar"><div class="mobile-brand"><span class="brand-mark">G<span>·</span></span><b>gpago</b></div><div class="topbar-spacer"></div><span class="mode-chip">${icon('shield-check')} Cuenta segura</span><button class="avatar" data-page="perfil" aria-label="Ir a perfil">${esc(initials())}</button></header>
    <div class="content-wrap">${content}</div><footer class="page-footer"><span>GPago · Pagos simples, con calma</span><span>Tu información está protegida</span></footer></main>
  </div>`;
}

function publicHeader() {
  return `<header class="public-header"><div class="public-header-inner"><a class="brand" href="#" data-page="landing"><span class="brand-mark">G<span>·</span></span><span>gpago<small>CUENTA DIGITAL</small></span></a><nav class="public-nav"><a href="#" data-page="landing">Tu cuenta</a><a href="#beneficios">Beneficios</a><button class="btn btn-primary public-nav-cta" data-page="registro">Abrir cuenta ${icon('arrow-right')}</button></nav></div></header>`;
}

function renderLanding() {
  app.innerHTML = `<div class="landing">${publicHeader()}<main class="landing-grid"><section class="landing-copy"><div class="hero-kicker"><span></span> TU CUENTA DIGITAL PARA CADA DÍA</div><h1>Tu dinero, en movimiento.<em>Tu día, más ligero.</em></h1><p>Una forma más clara de administrar tu cuenta y resolver tus pagos de servicios desde un mismo espacio.</p><div class="landing-specimen" aria-hidden="true"><div class="landing-specimen-head"><span>SALDO DISPONIBLE · MXN</span><span class="specimen-tag">${icon('shield-check')} Cuenta protegida</span></div><div class="landing-specimen-value">$ ••••••</div><div class="landing-specimen-grid"><div class="landing-specimen-item"><span>CUENTA DIGITAL</span><b>Pagos y recargas</b><small>Sin comisiones ocultas</small></div><div class="landing-specimen-item"><span>ACTIVIDAD</span><b>Comprobantes al instante</b><small>Registro claro de operaciones</small></div></div></div><ul class="hero-benefits" id="beneficios"><li><span>${icon('check2')}</span> Revisa tu saldo y tu actividad fácilmente</li><li><span>${icon('check2')}</span> Organiza los pagos de tus servicios</li><li><span>${icon('check2')}</span> Protege tu acceso con verificación por correo</li></ul><div class="landing-foot"><span>${icon('sun')} Hecha para tu día a día</span><span>Acceso protegido con OTP</span></div></section><section class="auth-side"><div class="auth-card"><div class="auth-title"><span class="mini-kicker">QUÉ BUENO TENERTE DE VUELTA</span><h2>Entra a tu cuenta</h2><p>Continúa donde lo dejaste.</p></div><form id="login-form" class="form-stack"><div class="form-error" id="login-error"></div>${field('correo','Correo electrónico','email','',true)}${field('password','Contraseña','password','',true)}<div class="form-row between"><label class="check-label"><input type="checkbox"> Recordarme en este dispositivo</label><button class="text-button" type="button" data-page="restablecer">¿Olvidaste tu contraseña?</button></div><button class="btn btn-primary full" type="submit">Continuar ${icon('arrow-right')}</button></form><div class="auth-divider"><span>¿Primera vez por aquí?</span></div><button class="btn btn-outline full" data-page="registro">Crear cuenta</button><p class="fine-print">Al continuar aceptas los términos de uso y el aviso de privacidad.</p></div><div class="help-line">¿Necesitas ayuda? <a href="mailto:soporte@gpago.local">Contáctanos</a></div></section></main></div>`;
}

function renderOtp() {
  const challenge = state.otp;
  app.innerHTML = `<div class="public-page">${publicHeader()}<main class="narrow-auth"><div class="auth-card otp-card"><div class="otp-symbol">${icon('envelope-check')}</div><div class="mini-kicker">VERIFICACIÓN DE SEGURIDAD</div><h1>Revisa tu correo</h1><p>Enviamos un código de acceso a <b>${esc(challenge?.correoEnmascarado || 'tu correo')}</b>. El código vence en tres minutos.</p><form id="otp-form" class="form-stack"><div class="form-error" id="otp-error"></div><label class="field otp-field"><span>Código de seis dígitos</span><input name="codigoOtp" inputmode="numeric" data-numeric="integer" autocomplete="one-time-code" maxlength="6" pattern="[0-9]{6}" placeholder="000000" required></label><button class="btn btn-primary full" type="submit">Verificar código ${icon('arrow-right')}</button></form><button class="text-button centered" data-action="resend-otp">Enviar otro código</button><button class="subtle-button centered" data-action="back-login">Volver al acceso</button></div></main></div>`;
}

function renderConflict() {
  const datos = state.conflict?.datos || {};
  app.innerHTML = `<div class="public-page">${publicHeader()}<main class="narrow-auth"><div class="auth-card conflict-card"><div class="conflict-icon">${icon('arrow-repeat')}</div><div class="mini-kicker">SESIÓN ACTIVA</div><h1>Ya tienes una sesión abierta</h1><p>Al confirmar, cerraremos la sesión anterior para continuar en este dispositivo.</p><div class="session-compare"><span><small>ACTUAL</small><b>${esc(datos.plataformaActiva || 'WEB')}</b></span><span class="compare-arrow">${icon('arrow-right')}</span><span><small>NUEVA</small><b>${esc(datos.plataformaNueva || state.otp?.plataforma || 'WEB')}</b></span></div><button class="btn btn-primary full" data-action="replace-session">Cerrar la anterior y continuar</button><button class="subtle-button centered" data-action="back-login">Cancelar</button></div></main></div>`;
}

async function renderRegister() {
  const [sexos, nacionalidades, estados, ocupaciones] = await Promise.all([
    api('/catalogos/sexos'), api('/catalogos/nacionalidades'), api('/catalogos/estados-civiles'),api('/catalogos/ocupaciones'),
  ]);
  state.occupations=ocupaciones.data||[];
  const adultCutoff = new Date(); adultCutoff.setFullYear(adultCutoff.getFullYear() - 18);
  const maxBirthDate = `${adultCutoff.getFullYear()}-${String(adultCutoff.getMonth()+1).padStart(2,'0')}-${String(adultCutoff.getDate()).padStart(2,'0')}`;
  const step=(number,title,description,content)=>`<section class="form-section register-step" data-register-step="${number}" ${number===1?'':'hidden'}><div class="section-heading"><span>${String(number).padStart(2,'0')}</span><div><h2>${title}</h2><p>${description}</p></div></div>${content}</section>`;
  app.innerHTML = `<div class="public-page">${publicHeader()}<main class="register-wrap"><div class="register-heading"><button class="text-button" data-page="landing">${icon('arrow-left')} Volver</button><div class="mini-kicker">EMPIEZA EN UNOS MINUTOS</div><h1>Tu cuenta, a tu manera.</h1><p>Completa tus datos para crear tu cuenta digital.</p></div><div class="register-progress"><div><span id="register-step-label">Paso 1 de 7</span><span id="register-step-name">Nombres</span></div><progress id="register-progress" max="7" value="1"></progress><nav aria-label="Pasos de registro">${['Nombres','Nacimiento y nacionalidad','CURP y RFC','Domicilio','Contacto','Ocupación','Seguridad y revisión'].map((name,i)=>`<span class="register-step-dot ${i===0?'current':''}" data-step-dot="${i+1}" title="${name}">${i+1}</span>`).join('')}</nav></div><form id="register-form" class="register-form" novalidate>
    ${step(1,'Nombres','Escribe tu nombre como aparece en tus documentos.',`<div class="form-grid">${field('nombre','Nombre','text','',true)}${field('segundoNombre','Segundo nombre')}${field('apellidoPaterno','Apellido paterno','text','',true)}${field('apellidoMaterno','Apellido materno','text','',true)}</div>`)}
    ${step(2,'Nacimiento y nacionalidad','Completa tus datos de nacimiento.',`<div class="form-grid"><label class="field"><span>Fecha de nacimiento</span><input name="fechaNacimiento" type="date" max="${maxBirthDate}" required></label>${select('sexoId','Sexo',sexos.data)}${select('nacionalidadId','Nacionalidad',nacionalidades.data)}${select('estadoCivilId','Estado civil',estados.data)}${select('entidadNacimiento','Entidad de nacimiento',entidadesNacimiento)}</div>`)}
    ${step(3,'CURP y RFC','Te sugerimos una base editable con los datos que ya ingresaste.',`<div class="note-box"><span>${icon('exclamation-circle')}</span><p><b>Importante:</b> revisa tus datos y confirma que la CURP y el RFC coincidan con tus documentos antes de enviar. Puedes corregir cualquier carácter.</p></div><div class="form-grid"><label class="field"><span>CURP</span><input name="curp" type="text" maxlength="18" minlength="18" pattern="[A-Za-z0-9]{18}" autocomplete="off" autocapitalize="characters" required><small>18 caracteres exactos. Revisa tu constancia CURP.</small></label><label class="field"><span>RFC</span><input name="rfc" type="text" maxlength="13" minlength="13" pattern="[A-Za-zÑñ&]{4}[0-9]{6}[A-Za-z0-9]{3}" autocomplete="off" autocapitalize="characters" required><small>13 caracteres exactos. Revisa tu constancia fiscal.</small></label></div>`)}
    ${step(4,'Domicilio','Busca tu código postal para elegir la colonia correcta.',`<div class="postal-search"><label class="field"><span>Código postal</span><input id="postal-code" name="codigoPostal" inputmode="numeric" data-numeric="integer" maxlength="5" pattern="[0-9]{5}" placeholder="00000" required></label><button class="btn btn-outline" id="postal-search" type="button">Buscar colonia</button></div><label class="field"><span>Colonia y municipio</span><select name="asentamientoId" id="settlement-select" required><option value="">Primero consulta tu código postal</option></select></label><div class="form-grid"><label class="field"><span>País</span><input value="México" readonly></label>${field('calle','Calle','text','',true)}${field('numeroExterior','Número exterior','text','',true)}${field('numeroInterior','Número interior')}</div><input type="hidden" name="paisId" value="1">`)}
    ${step(5,'Contacto','Usaremos estos datos para proteger el acceso a tu cuenta.',`<div class="form-grid">${field('telefonoMovil','Celular (10 dígitos)','tel','',true)}${field('telefonoAlternativo','Teléfono alternativo','tel')}${field('correo','Correo electrónico','email','',true)}</div>`)}
    ${step(6,'Ocupación','Cuéntanos un poco sobre tu actividad e ingresos.',`<div class="form-grid">${catalogSelect('ocupacion','Ocupación',state.occupations,'descripcion')}${field('empresa','Empresa','text','',true)}${field('ingresoMensual','Ingreso mensual (MXN)','text','',true,'Hasta 2 decimales.')}</div>`)}
    ${step(7,'Seguridad y revisión','Verifica tus datos y crea una contraseña.',`<div class="note-box"><span>${icon('exclamation-circle')}</span><p><b>Importante:</b> revisa todos tus datos antes de enviar, especialmente tu CURP y RFC.</p></div><div id="register-review" class="register-review"></div><div class="form-grid">${field('rawPassword','Contraseña','password','',true,'Mínimo 6 caracteres.')}</div><label class="check-label consent"><input name="aceptaPrivacidad" type="checkbox" value="true" required> Acepto el aviso de privacidad.</label>`)}
    <div class="form-error" id="register-error"></div><div class="register-actions"><button class="btn btn-outline" type="button" data-register-prev hidden>${icon('arrow-left')} Anterior</button><button class="btn btn-primary" type="button" data-register-next>Siguiente ${icon('arrow-right')}</button><button class="btn btn-primary" type="submit" data-register-submit hidden>Crear mi cuenta ${icon('arrow-right')}</button></div>
  </form></main></div>`;
  updateRegisterWizard(document.querySelector('#register-form'),1);
}

function updateRegisterWizard(form,number){
  const stepNumber=Math.max(1,Math.min(7,number));form.dataset.registerStep=String(stepNumber);
  form.querySelectorAll('[data-register-step]').forEach(section=>{section.hidden=Number(section.dataset.registerStep)!==stepNumber;});
  form.querySelectorAll('[data-step-dot]').forEach(dot=>{const n=Number(dot.dataset.stepDot);dot.classList.toggle('current',n===stepNumber);dot.classList.toggle('complete',n<stepNumber);});
  document.querySelector('#register-step-label').textContent=`Paso ${stepNumber} de 7`;
  document.querySelector('#register-step-name').textContent=['Nombres','Nacimiento y nacionalidad','CURP y RFC','Domicilio','Contacto','Ocupación','Seguridad y revisión'][stepNumber-1];
  document.querySelector('#register-progress').value=stepNumber;
  form.querySelector('[data-register-prev]').hidden=stepNumber===1;
  form.querySelector('[data-register-next]').hidden=stepNumber===7;
  form.querySelector('[data-register-submit]').hidden=stepNumber!==7;
  syncClaveInputs(form);
  if(stepNumber===7)renderRegisterReview(form);
}

function renderRegisterReview(form){
  const values=Object.fromEntries(new FormData(form).entries());
  const colonia=form.querySelector('#settlement-select option:checked')?.textContent;
  const summary=[['Nombre',[values.nombre,values.segundoNombre,values.apellidoPaterno,values.apellidoMaterno].filter(Boolean).join(' ')],['Fecha de nacimiento',values.fechaNacimiento],['Entidad de nacimiento',values.entidadNacimiento],['Sexo',form.querySelector('[name="sexoId"] option:checked')?.textContent],['Nacionalidad',form.querySelector('[name="nacionalidadId"] option:checked')?.textContent],['Estado civil',form.querySelector('[name="estadoCivilId"] option:checked')?.textContent],['CURP',values.curp?.toUpperCase()],['RFC',values.rfc?.toUpperCase()],['Correo',values.correo],['Celular',values.telefonoMovil],['Teléfono alternativo',values.telefonoAlternativo],['Ocupación',values.ocupacion],['Empresa',values.empresa],['Ingreso mensual',values.ingresoMensual?mxn(Number(values.ingresoMensual)):null],['Domicilio',[values.calle,values.numeroExterior,values.numeroInterior,colonia,values.codigoPostal].filter(Boolean).join(', ')]];
  document.querySelector('#register-review').innerHTML=`<div class="mini-kicker">REVISA ANTES DE CONTINUAR</div><dl>${summary.map(([label,value])=>`<div><dt>${label}</dt><dd>${esc(value||'Pendiente')}</dd></div>`).join('')}</dl>`;
}

function renderReset() {
  app.innerHTML = `<div class="public-page">${publicHeader()}<main class="narrow-auth"><div class="auth-card"><button class="text-button" data-page="landing">${icon('arrow-left')} Volver</button><div class="mini-kicker">RECUPERACIÓN DE ACCESO</div><h1>Restablece tu contraseña</h1><p>Te enviaremos un enlace de un solo uso al correo registrado.</p><form id="reset-request-form" class="form-stack">${field('correo','Correo electrónico','email','',true)}<button class="btn btn-primary full" type="submit">Enviar instrucciones</button></form><div class="form-divider"></div><p class="muted">¿Ya recibiste tu código?</p><form id="reset-complete-form" class="form-stack">${field('token','Token recibido por correo','text','',true)}${field('passwordNueva','Nueva contraseña','password','',true,'8+ caracteres, mayúscula, minúscula, número y símbolo.') }<button class="btn btn-outline full" type="submit">Guardar contraseña</button></form></div></main></div>`;
}

function renderHome() {
  const client = state.client || {};
  const account = state.accounts[0];
  const sim = state.simBalances[account?.cuentaId];
  return shell(`<section class="page-head"><div><div class="mini-kicker">${new Intl.DateTimeFormat('es-MX',{weekday:'long',day:'numeric',month:'long'}).format(new Date()).toUpperCase()}</div><h1>Hola, ${esc(client.nombre || 'bienvenido')}.</h1><p>Tu cuenta está lista. Estos son tus pendientes de hoy.</p></div><button class="btn btn-primary" data-page="pagar">${icon('arrow-up-right')} Hacer un pago</button></section>
    <section class="dashboard-grid"><article class="balance-card"><div class="balance-top"><span class="balance-label">SALDO DISPONIBLE</span><span class="card-dot">${icon('asterisk')}</span></div><div class="balance-value">${sim ? mxn(sim.disponible) : '—'}</div><div class="balance-foot"><span>Cuenta •• ${esc(account?.numeroCuenta?.slice(-4) || '—')}</span><button class="balance-refresh" data-action="refresh-balance">Actualizar saldo&nbsp; ${icon('arrow-clockwise')}</button></div><div class="balance-orbit"></div></article><article class="account-card"><div class="card-head"><div><span class="mini-kicker">TU CUENTA DIGITAL</span><h2>Todo listo para pagar</h2></div><span class="status-pill"><i></i> ACTIVA</span></div><div class="account-number">•••• &nbsp; •••• &nbsp; •••• &nbsp; ${esc(account?.numeroCuenta?.slice(-4) || '—')}</div><div class="account-meta"><span>Titular<b>${esc([client.nombre,client.apellidoPaterno].filter(Boolean).join(' ') || '—')}</b></span><span>Moneda<b>MXN · Peso mexicano</b></span></div></article></section>
    <section class="quick-actions"><div class="section-title"><div><div class="mini-kicker">A MANO</div><h2>¿Qué quieres hacer?</h2></div></div><div class="action-grid"><button class="action-card" data-page="pagar"><span class="action-symbol coral">${icon('receipt')}</span><b>Pagar un servicio</b><small>Servicios y recargas</small><span class="action-arrow">${icon('arrow-right')}</span></button><button class="action-card" data-page="historial"><span class="action-symbol jade">${icon('clock-history')}</span><b>Ver actividad</b><small>Movimientos recientes</small><span class="action-arrow">${icon('arrow-right')}</span></button><button class="action-card" data-page="perfil"><span class="action-symbol sand">${icon('person')}</span><b>Mi información</b><small>Perfil y cuenta</small><span class="action-arrow">${icon('arrow-right')}</span></button></div></section>
    <section class="activity-preview"><div class="section-title"><div><div class="mini-kicker">MOVIMIENTOS RECIENTES</div><h2>Tu actividad</h2></div><button class="text-button" data-page="historial">Ver todo&nbsp; ${icon('arrow-right')}</button></div><div id="home-history" class="activity-list">${Array.from({length:3},()=>'<div class="activity-skeleton"><span class="skeleton-block skeleton-icon"></span><span class="skeleton-copy"><i class="skeleton-block"></i><i class="skeleton-block short"></i></span><i class="skeleton-block amount"></i></div>').join('')}</div></section>`);
}

function renderPay() {
  const products = state.products;
  const accounts = state.simAccounts;
  return shell(`<section class="page-head compact"><div><div class="mini-kicker">PAGOS DE SERVICIOS</div><h1>Un pendiente menos.</h1><p>Elige el servicio. Lo demás es sencillo.</p></div></section>
    <div class="pay-layout"><section class="pay-main"><form id="pay-form" class="pay-card form-stack"><div class="step-indicator"><span class="step-current">01</span><span class="step-line"></span><span>02</span><span class="step-line"></span><span>03</span></div><div><div class="mini-kicker">NUEVO PAGO</div><h2>Datos del servicio</h2><p class="muted">Revisa los datos antes de confirmar. Este flujo es de demostración y no genera un cargo bancario.</p></div><label class="field"><span>Servicio</span><select name="productKey" id="product-choice" required><option value="">Elige un servicio</option>${products.map((p,i)=>`<option value="${i}">${esc(p.nombre)}</option>`).join('')}</select></label><div id="product-preview" class="product-preview" aria-live="polite"><span class="product-preview-icon">${icon('collection')}</span><p>Elige un servicio para ver sus detalles e importe permitido.</p></div><label class="field"><span>Cuenta de origen</span><select name="cuentaId" required><option value="">Selecciona una cuenta</option>${accounts.map(a=>`<option value="${a.cuentaId}">Cuenta •• ${esc(a.terminacion)} · ${esc(a.moneda)}</option>`).join('')}</select></label><label class="field"><span id="destination-label">Referencia o número de servicio</span><input name="destino" id="destination-input" placeholder="Elige un servicio primero" minlength="5" maxlength="100" required><small id="destination-help" class="field-help">Al elegir el servicio te diremos qué dato usar. Los pagos de esta pantalla son de demostración.</small></label><div class="form-grid pay-amount-grid"><label class="field"><span>Monto (MXN)</span><input name="monto" id="amount-input" type="number" min="1" step="0.01" placeholder="0.00" required></label></div><div class="note-box"><span>${icon('info-circle')}</span><p>Confirma que el servicio, la referencia y el monto sean correctos. El resultado de esta compra es ficticio.</p></div><button class="btn btn-primary full" type="submit">Continuar con el pago ${icon('arrow-right')}</button></form></section><aside class="pay-aside"><div class="aside-card"><div class="mini-kicker">ANTES DE CONTINUAR</div><h3>Un pendiente, paso a paso.</h3><ul class="check-list"><li><span>${icon('shield-check')}</span><p>La referencia se conserva protegida.</p></li><li><span>${icon('check2')}</span><p>Revisas el importe antes de confirmar.</p></li><li><span>${icon('journal-check')}</span><p>Las compras confirmadas quedan en tu historial.</p></li></ul></div></aside></div><div id="payment-result"></div>`);
}

function renderHistory() {
  return shell(`<section class="page-head"><div><div class="mini-kicker">COMPRAS CONFIRMADAS</div><h1>Tu historial</h1><p>Un registro claro de las operaciones que sí quedaron confirmadas.</p></div><button class="btn btn-outline" data-action="refresh-history">${icon('arrow-clockwise')}&nbsp; Actualizar</button></section><section class="table-card"><div class="table-head"><div><span class="mini-kicker">PAGOS EXITOSOS</span><h2>Operaciones registradas</h2></div><span class="count-chip">${state.history.length} compras</span></div><div class="activity-list">${historyRows(state.history)}</div></section>`);
}

function historyRows(items) {
  if (!items?.length) return `<div class="empty-state"><span>${icon('journal-check')}</span><h3>Aún no hay compras confirmadas</h3><p>Cuando completes una operación, aparecerá aquí junto con su comprobante.</p><button class="btn btn-outline" data-page="pagar">Hacer un pago</button></div>`;
  return items.map(item=>`<div class="activity-row"><span class="activity-icon success">${statusIcon(item.estado)}</span><div class="activity-info"><b>${esc(item.nombreProducto || `${item.idServicio} · ${item.idProducto}`)}</b><small>${formatDate(item.creadoEn)} · ${esc(item.destinoEnmascarado)}</small></div><div class="activity-amount"><b>${mxn(item.monto)}</b><span class="status-text success">Confirmado</span></div><button class="icon-button" aria-label="Ver comprobante" data-ticket="${esc(item.id)}">${icon('arrow-up-right')}</button></div>`).join('');
}

function formatDate(value) { try { return new Intl.DateTimeFormat('es-MX',{dateStyle:'medium',timeStyle:'short'}).format(new Date(value)); } catch { return ''; } }
function statusClass(status) { return ({CAPTURADO:'success',FALLIDO:'danger',UNKNOWN:'pending',RESERVADO:'pending'})[status] || 'pending'; }
function statusLabel(status) { return ({CAPTURADO:'Registrado',FALLIDO:'Rechazado',UNKNOWN:'Pendiente de confirmar',RESERVADO:'En proceso'})[status] || status; }
function statusIcon(status) { return status === 'CAPTURADO' ? icon('check2-circle') : status === 'FALLIDO' ? icon('x-circle') : icon('clock-history'); }

function renderProfile() {
  const c = state.client || {};
  const d = c.domicilio || {};
  const activeTab = ['datos', 'domicilio', 'seguridad'].includes(state.profileTab) ? state.profileTab : 'datos';
  const tabs = [
    ['datos', 'person', 'Datos personales'],
    ['domicilio', 'geo-alt', 'Domicilio'],
    ['seguridad', 'shield-lock', 'Seguridad y contraseña'],
  ];

  const datosPanel = `<form id="profile-personal-form" class="profile-panel">
    <div class="profile-group">
      <div class="profile-group-head"><span class="mini-kicker">IDENTIDAD</span><h3>Nombre completo</h3></div>
      <div class="form-grid">${field('nombre','Nombre','text',c.nombre,true)}${field('apellidoPaterno','Apellido paterno','text',c.apellidoPaterno,true)}${field('apellidoMaterno','Apellido materno','text',c.apellidoMaterno,true)}</div>
    </div>
    <div class="profile-group">
      <div class="profile-group-head"><span class="mini-kicker">CONTACTO</span><h3>Medios de contacto</h3></div>
      <div class="form-grid">${field('correo','Correo electrónico','email',c.correo,true)}${field('telefonoMovil','Celular','tel',c.telefonoMovil,true)}${field('telefonoAlternativo','Teléfono alternativo','tel',c.telefonoAlternativo || '')}</div>
    </div>
    <div class="profile-group">
      <div class="profile-group-head"><span class="mini-kicker">ACTIVIDAD</span><h3>Ocupación</h3></div>
      <div class="form-grid">${catalogSelect('ocupacion','Ocupación',state.occupations,'descripcion',c.ocupacion||'')}${field('empresa','Empresa','text',c.empresa || '',true)}</div>
    </div>
    <div class="profile-actions"><button class="btn btn-primary" type="submit">Guardar datos personales ${icon('arrow-right')}</button></div>
  </form>`;

  const domicilioPanel = `<form id="profile-address-form" class="profile-panel">
    <div class="profile-group">
      <div class="profile-group-head"><span class="mini-kicker">UBICACIÓN REGISTRADA</span><h3>Dirección</h3></div>
      <div class="form-grid">${field('calle','Calle','text',d.calle || '',true)}${field('numeroExterior','Número exterior','text',d.numeroExterior || '',true)}${field('codigoPostal','Código postal','text',d.codigoPostal || '',true)}<label class="field"><span>País</span><input value="México" readonly><input type="hidden" name="paisId" value="${esc(d.paisId || 1)}"></label></div>
    </div>
    <div class="profile-actions"><button class="btn btn-primary" type="submit">Guardar domicilio ${icon('arrow-right')}</button></div>
  </form>`;

  const seguridadPanel = `<div class="profile-panel">
    <div class="profile-group">
      <div class="security-card"><span>${icon('shield-check')}</span><div><b>Tu acceso está protegido</b><p>Inicio de sesión con código OTP por correo y una única sesión activa por cuenta.</p></div></div>
    </div>
    <form id="password-form" class="profile-group">
      <div class="profile-group-head"><span class="mini-kicker">CREDENCIALES</span><h3>Cambiar contraseña</h3><p class="muted">Al actualizar tu contraseña se cerrará la sesión actual para que vuelvas a ingresar.</p></div>
      <div class="profile-password-field">${field('nuevaPassword','Nueva contraseña','password','',true,'8+ caracteres, mayúscula, minúscula, número y símbolo.')}</div>
      <div class="profile-actions"><button class="btn btn-primary" type="submit">Actualizar contraseña ${icon('arrow-right')}</button></div>
    </form>
    <div class="profile-group">
      <div class="profile-group-head"><span class="mini-kicker">SESIÓN ACTIVA</span><h3>Cerrar sesión en este dispositivo</h3><p class="muted">Sal de tu cuenta de forma segura cuando termines tus operaciones.</p></div>
      <div class="profile-actions"><button class="btn btn-outline" type="button" data-action="logout">${icon('box-arrow-right')} Cerrar sesión</button></div>
    </div>
  </div>`;

  const panel = activeTab === 'domicilio' ? domicilioPanel : activeTab === 'seguridad' ? seguridadPanel : datosPanel;

  return shell(`<section class="page-head"><div><div class="mini-kicker">DATOS DE CUENTA</div><h1>Mi perfil</h1><p>Administra tu información personal, domicilio y seguridad por separado.</p></div><span class="role-chip">${esc(state.profile?.rol || 'CLIENTE')}</span></section>
    <div class="profile-identity"><span class="profile-avatar">${esc(initials())}</span><div><b>${esc([c.nombre,c.apellidoPaterno,c.apellidoMaterno].filter(Boolean).join(' ') || state.profile?.correo)}</b><small>${esc(state.profile?.correo || '')}</small></div><span class="version-label">Versión ${esc(c.version ?? '—')}</span></div>
    <div class="tab-row profile-tabs" role="tablist">${tabs.map(([id, glyph, label]) => `<button type="button" role="tab" aria-selected="${activeTab===id}" class="tab-button ${activeTab===id?'selected':''}" data-profile-tab="${id}">${icon(glyph)} ${label}</button>`).join('')}</div>
    ${panel}`);
}

function filterClientsList(list, query = state.clientQuery, status = state.clientStatus, sort = state.clientSort) {
  const q = String(query || '').trim().toLowerCase();
  const filtered = list.filter(c => {
    if (status === 'active' && !c.activo) return false;
    if (status === 'inactive' && c.activo) return false;
    if (!q) return true;
    const full = [c.nombre, c.segundoNombre, c.apellidoPaterno, c.apellidoMaterno, c.correo].filter(Boolean).join(' ').toLowerCase();
    return full.includes(q);
  });
  const nameOf = c => [c.nombre, c.segundoNombre, c.apellidoPaterno, c.apellidoMaterno].filter(Boolean).join(' ').trim();
  return [...filtered].sort((a, b) => {
    if (sort === 'name-desc') return nameOf(b).localeCompare(nameOf(a), 'es', { sensitivity: 'base' });
    if (sort === 'recent') return Number(b.id || 0) - Number(a.id || 0);
    if (sort === 'oldest') return Number(a.id || 0) - Number(b.id || 0);
    return nameOf(a).localeCompare(nameOf(b), 'es', { sensitivity: 'base' });
  });
}

function filterUsersList(list, query = state.userQuery, roleFilter = state.userRoleFilter, sort = state.userSort) {
  const q = String(query || '').trim().toLowerCase();
  const filtered = list.filter(u => {
    if (roleFilter !== 'all' && u.rol !== roleFilter) return false;
    if (!q) return true;
    const full = [u.nombreCompleto, u.correo, u.rol].filter(Boolean).join(' ').toLowerCase();
    return full.includes(q);
  });
  const nameOf = u => String(u.nombreCompleto || u.correo || '').trim();
  return [...filtered].sort((a, b) => {
    if (sort === 'name-desc') return nameOf(b).localeCompare(nameOf(a), 'es', { sensitivity: 'base' });
    if (sort === 'id-asc') return Number(a.id || 0) - Number(b.id || 0);
    if (sort === 'id-desc') return Number(b.id || 0) - Number(a.id || 0);
    return nameOf(a).localeCompare(nameOf(b), 'es', { sensitivity: 'base' });
  });
}

function paginateList(list, page, pageSize) {
  const total = list.length;
  if (!pageSize || pageSize <= 0) {
    return { items: list, page: 1, totalPages: 1, start: total ? 1 : 0, end: total, total, pageSize: 0 };
  }
  const totalPages = Math.max(1, Math.ceil(total / pageSize));
  const safePage = Math.min(Math.max(1, page), totalPages);
  const startIdx = (safePage - 1) * pageSize;
  const items = list.slice(startIdx, startIdx + pageSize);
  return {
    items,
    page: safePage,
    totalPages,
    start: total ? startIdx + 1 : 0,
    end: startIdx + items.length,
    total,
    pageSize,
  };
}

function paginationMarkup(kind, meta) {
  if (!meta.total) return '';
  const canMore = meta.pageSize > 0 && meta.end < meta.total;
  const canLess = meta.pageSize === 0 || meta.pageSize > 5;
  return `<div class="pagination-bar">
    <span class="pagination-summary">Mostrando ${meta.start}–${meta.end} de ${meta.total}</span>
    <div class="pagination-controls">
      <label class="page-size-wrap"><span>Por página</span><select data-page-size="${kind}">
        <option value="5" ${meta.pageSize===5?'selected':''}>5</option>
        <option value="10" ${meta.pageSize===10?'selected':''}>10</option>
        <option value="20" ${meta.pageSize===20?'selected':''}>20</option>
        <option value="50" ${meta.pageSize===50?'selected':''}>50</option>
        <option value="0" ${meta.pageSize===0?'selected':''}>Todos</option>
      </select></label>
      ${canMore ? `<button class="btn btn-quiet small" type="button" data-page-more="${kind}">Mostrar más</button>` : ''}
      ${canLess ? `<button class="btn btn-quiet small" type="button" data-page-less="${kind}">Mostrar menos</button>` : ''}
      ${meta.totalPages > 1 ? `<div class="page-steppers">
        <button class="btn btn-outline small" type="button" data-page-prev="${kind}" ${meta.page<=1?'disabled':''}>${icon('chevron-left')} Anterior</button>
        <span class="page-indicator">${meta.page} / ${meta.totalPages}</span>
        <button class="btn btn-outline small" type="button" data-page-next="${kind}" ${meta.page>=meta.totalPages?'disabled':''}>Siguiente ${icon('chevron-right')}</button>
      </div>` : ''}
    </div>
  </div>`;
}

function renderAdmin() {
  const tabs = [];
  if (has('permisoConsultaClientes')) tabs.push(['clientes', 'people', 'Clientes']);
  if (has('permisoConsultaClientes') && (has('permisoGestionRoles') || has('permisoRestablecimiento'))) tabs.push(['usuarios', 'person-gear', 'Usuarios y roles']);
  if (has('permisoFondeoDemo') && has('permisoConsultaClientes')) tabs.push(['fondeo', 'wallet2', 'Agregar saldo']);
  if (!tabs.some(([id]) => id === state.adminTab)) state.adminTab = tabs[0]?.[0] || '';

  const totalClients = state.allClients.length;
  const activeAccounts = state.allClients.reduce((acc, c) => acc + (c.activo ? (c.cuentas || []).filter(a => a.activa).length : 0), 0);
  const totalUsers = state.allUsers.length;

  const content = state.adminTab === 'clientes' ? renderAdminClients()
    : state.adminTab === 'usuarios' ? renderAdminUsers()
    : state.adminTab === 'fondeo' ? renderAdminFunding()
    : `<section class="table-card empty-state"><span>${icon('shield-lock')}</span><h2>Sin herramientas asignadas</h2><p>Tu cuenta ejecutiva no tiene permisos administrativos activos.</p></section>`;

  return shell(`<section class="page-head"><div><div class="mini-kicker">HERRAMIENTAS DE EQUIPO</div><h1>Gestión</h1><p>Administración de clientes, cuentas y permisos.</p></div><button class="btn btn-outline small" type="button" data-action="refresh-admin">${icon('arrow-clockwise')} Actualizar listado</button></section>
    <div class="admin-metrics">
      <div class="admin-metric"><span>CLIENTES REGISTRADOS</span><b>${totalClients}</b></div>
      <div class="admin-metric"><span>CUENTAS ACTIVAS</span><b>${activeAccounts}</b></div>
      <div class="admin-metric"><span>USUARIOS EN SISTEMA</span><b>${totalUsers}</b></div>
    </div>
    ${tabs.length ? `<div class="tab-row profile-tabs">${tabs.map(([id, glyph, label]) => `<button type="button" class="tab-button ${state.adminTab===id?'selected':''}" data-tab="${id}">${icon(glyph)} ${label}</button>`).join('')}</div>` : ''}
    ${content}`);
}

function clientRowsMarkup(items, query) {
  if (state.adminLoading && !state.allClients.length) {
    return `<div class="loading-line">Cargando clientes…</div>`;
  }
  if (!items.length) {
    return `<div class="empty-state compact-empty"><span>${icon('search')}</span><h3>${query ? 'Sin coincidencias' : 'No hay clientes registrados'}</h3><p>${query ? 'Prueba con otro nombre o correo, o limpia el filtro para ver todos.' : 'Los clientes registrados aparecerán aquí automáticamente.'}</p></div>`;
  }
  return items.map(c => {
    const accounts = (c.cuentas || []).filter(a => a.activa);
    const account = accounts[0];
    const ending = account?.numeroCuenta ? String(account.numeroCuenta).slice(-4) : null;
    return `<article class="admin-client">
      <div class="client-main">
        <span class="avatar light-avatar">${esc((c.nombre || 'G')[0].toUpperCase())}</span>
        <div class="client-info">
          <b>${esc([c.nombre, c.segundoNombre, c.apellidoPaterno, c.apellidoMaterno].filter(Boolean).join(' '))}</b>
          <small>${esc(c.correo)}${ending ? ` · Cuenta •• ${esc(ending)}` : ''}</small>
        </div>
        <span class="status-pill ${c.activo ? '' : 'inactive'}"><i></i>${c.activo ? 'ACTIVO' : 'INACTIVO'}</span>
      </div>
      <div class="client-actions">
        ${has('permisoFondeoDemo') ? `<button class="btn btn-quiet small" ${account && c.activo ? `data-open-funding="${esc(account.cuentaId)}"` : 'disabled title="El cliente no tiene una cuenta activa"'}>${icon('plus-circle')} Agregar saldo</button>` : ''}
        ${has('permisoEdicionClientes') ? `<button class="btn btn-outline small" data-client-toggle="${esc(c.id)}" data-active="${c.activo ? 'true' : 'false'}">${c.activo ? 'Dar de baja' : 'Reactivar'}</button>` : ''}
      </div>
    </article>`;
  }).join('');
}

function renderAdminClients() {
  const filtered = filterClientsList(state.allClients);
  const meta = paginateList(filtered, state.clientPage, state.clientPageSize);
  state.clientPage = meta.page;
  const hasFilters = Boolean(state.clientQuery || state.clientStatus !== 'all' || state.clientSort !== 'name-asc');
  return `<section class="table-card">
    <div class="table-head">
      <div><span class="mini-kicker">EXPEDIENTES</span><h2>Directorio de clientes</h2></div>
      <span class="count-chip" id="admin-clients-count">${filtered.length} de ${state.allClients.length}</span>
    </div>
    <form id="client-search-form" class="filter-toolbar">
      <label class="field filter-search">
        <span>Nombre o correo</span>
        <div class="search-input-wrap">${icon('search')}<input name="q" type="text" value="${attr(state.clientQuery)}" placeholder="Buscar por nombre o correo..." data-admin-filter="clients" autocomplete="off"></div>
      </label>
      <label class="field">
        <span>Estado</span>
        <select name="status" data-admin-status="clients">
          <option value="all" ${state.clientStatus==='all'?'selected':''}>Todos</option>
          <option value="active" ${state.clientStatus==='active'?'selected':''}>Solo activos</option>
          <option value="inactive" ${state.clientStatus==='inactive'?'selected':''}>Solo inactivos</option>
        </select>
      </label>
      <label class="field">
        <span>Ordenar por</span>
        <select name="sort" data-admin-sort="clients">
          <option value="name-asc" ${state.clientSort==='name-asc'?'selected':''}>Nombre A–Z</option>
          <option value="name-desc" ${state.clientSort==='name-desc'?'selected':''}>Nombre Z–A</option>
          <option value="recent" ${state.clientSort==='recent'?'selected':''}>Más recientes</option>
          <option value="oldest" ${state.clientSort==='oldest'?'selected':''}>Más antiguos</option>
        </select>
      </label>
      <button class="filter-clear-btn" type="button" data-clear-filter="clients" title="Limpiar filtros" aria-label="Limpiar filtros" ${hasFilters ? '' : 'hidden'}>${icon('x-lg')}</button>
    </form>
    <div class="admin-results" id="admin-clients-list">${clientRowsMarkup(meta.items, state.clientQuery)}</div>
    <div id="admin-clients-pagination">${paginationMarkup('clients', meta)}</div>
  </section>`;
}

function userRowsMarkup(items, query) {
  if (state.adminLoading && !state.allUsers.length) {
    return `<div class="loading-line">Cargando usuarios…</div>`;
  }
  if (!items.length) {
    return `<div class="empty-state compact-empty"><span>${icon('search')}</span><h3>${query ? 'Sin coincidencias' : 'No hay usuarios registrados'}</h3><p>${query ? 'Prueba con otro nombre o correo.' : 'Los usuarios aparecerán aquí automáticamente.'}</p></div>`;
  }
  const perms = [
    ['permisoEdicionClientes', 'Editar clientes'],
    ['permisoHistorialAjeno', 'Historial ajeno'],
    ['permisoConsultaClientes', 'Consultar clientes'],
    ['permisoRestablecimiento', 'Restablecer acceso'],
    ['permisoGestionRoles', 'Gestionar roles'],
    ['permisoFondeoDemo', 'Fondeo demo'],
  ];
  return items.map(u => {
    const isSelf = Number(u.id) === Number(state.profile?.usuarioId);
    const labelName = u.nombreCompleto || u.correo;
    return `<article class="user-row">
      <div class="user-row-head">
        <span class="avatar light-avatar">${esc((labelName || 'U')[0].toUpperCase())}</span>
        <div class="user-info">
          <b>${esc(labelName)}</b>
          <small>${esc(u.correo)} · ID ${esc(u.id)}</small>
        </div>
        <span class="role-chip">${esc(u.rol)}</span>
        ${has('permisoRestablecimiento') && !isSelf ? `<button class="btn btn-outline small" type="button" data-exec-reset="${esc(u.id)}">${icon('envelope-check')} Restablecer</button>` : ''}
      </div>
      ${has('permisoGestionRoles') && !isSelf ? `<form class="role-form" data-role-form>
        <input type="hidden" name="usuarioId" value="${esc(u.id)}">
        <div class="role-form-top">
          <label class="role-select-wrap"><span>Rol</span><select name="rol" data-role-select><option value="CLIENTE" ${u.rol==='CLIENTE'?'selected':''}>Cliente</option><option value="EJECUTIVO" ${u.rol==='EJECUTIVO'?'selected':''}>Ejecutivo</option></select></label>
          <button class="btn btn-primary small" type="submit">Guardar permisos</button>
        </div>
        <div class="role-perms-grid">
          ${perms.map(([key, label]) => `<label class="check-label"><input data-role-permission name="${key}" type="checkbox" ${u[key]?'checked':''} ${u.rol==='CLIENTE'?'disabled':''}> ${label}</label>`).join('')}
        </div>
      </form>` : isSelf ? `<p class="muted self-note">Esta es tu cuenta activa; los cambios de rol propios están restringidos.</p>` : ''}
    </article>`;
  }).join('');
}

function renderAdminUsers() {
  const filtered = filterUsersList(state.allUsers);
  const meta = paginateList(filtered, state.userPage, state.userPageSize);
  state.userPage = meta.page;
  const hasFilters = Boolean(state.userQuery || state.userRoleFilter !== 'all' || state.userSort !== 'name-asc');
  return `<section class="table-card">
    <div class="table-head">
      <div><span class="mini-kicker">ACCESOS</span><h2>Usuarios y roles</h2></div>
      <span class="count-chip" id="admin-users-count">${filtered.length} de ${state.allUsers.length}</span>
    </div>
    <form id="user-search-form" class="filter-toolbar">
      <label class="field filter-search">
        <span>Nombre o correo</span>
        <div class="search-input-wrap">${icon('search')}<input name="q" type="text" value="${attr(state.userQuery)}" placeholder="Buscar por nombre o correo..." data-admin-filter="users" autocomplete="off"></div>
      </label>
      <label class="field">
        <span>Rol</span>
        <select name="role" data-admin-role="users">
          <option value="all" ${state.userRoleFilter==='all'?'selected':''}>Todos los roles</option>
          <option value="EJECUTIVO" ${state.userRoleFilter==='EJECUTIVO'?'selected':''}>Ejecutivo</option>
          <option value="CLIENTE" ${state.userRoleFilter==='CLIENTE'?'selected':''}>Cliente</option>
        </select>
      </label>
      <label class="field">
        <span>Ordenar por</span>
        <select name="sort" data-admin-sort="users">
          <option value="name-asc" ${state.userSort==='name-asc'?'selected':''}>Nombre A–Z</option>
          <option value="name-desc" ${state.userSort==='name-desc'?'selected':''}>Nombre Z–A</option>
          <option value="id-asc" ${state.userSort==='id-asc'?'selected':''}>ID ascendente</option>
          <option value="id-desc" ${state.userSort==='id-desc'?'selected':''}>ID descendente</option>
        </select>
      </label>
      <button class="filter-clear-btn" type="button" data-clear-filter="users" title="Limpiar filtros" aria-label="Limpiar filtros" ${hasFilters ? '' : 'hidden'}>${icon('x-lg')}</button>
    </form>
    <div class="admin-results" id="admin-users-list">${userRowsMarkup(meta.items, state.userQuery)}</div>
    <div id="admin-users-pagination">${paginationMarkup('users', meta)}</div>
  </section>`;
}

function renderAdminFunding() {
  const sourceClients = state.allClients.length ? state.allClients : state.searchClients;
  const activePairs = sourceClients.flatMap(c => (c.activo ? (c.cuentas || []).filter(a => a.activa) : []).map(a => ({ client: c, account: a })));
  const accounts = activePairs.map(({ client, account }) => {
    const name = [client.nombre, client.apellidoPaterno].filter(Boolean).join(' ');
    const digits = String(account.numeroCuenta || '').slice(-4);
    const detail = [account.tipoCuenta, digits ? `terminación ${digits}` : null, account.moneda].filter(Boolean).join(' · ');
    return `<option value="${esc(account.cuentaId)}" ${String(state.selectedFundingAccountId) === String(account.cuentaId) ? 'selected' : ''}>${esc(name)} — ${esc(detail)}</option>`;
  }).join('');
  const prompt = accounts ? 'Selecciona una persona y su cuenta' : 'No hay cuentas activas disponibles';
  const presets = [100, 500, 1000, 5000];
  return `<section class="table-card funding-panel">
    <div class="funding-head">
      <div class="funding-visual">${icon('wallet2')}</div>
      <div>
        <span class="mini-kicker">SALDOS DE CUENTA</span>
        <h2>Agregar saldo a una cuenta</h2>
        <p>Elige a quién y revisa la terminación de su cuenta. No se generará un cargo ni una transferencia bancaria.</p>
      </div>
    </div>
    <form id="funding-form" class="funding-form">
      <div class="form-grid funding-grid">
        <label class="field">
          <span>Cliente y cuenta</span>
          <select name="cuentaId" required><option value="">${esc(prompt)}</option>${accounts}</select>
          <small>${activePairs.length} ${activePairs.length === 1 ? 'cuenta activa disponible' : 'cuentas activas disponibles'}.</small>
        </label>
        ${field('monto', 'Monto (MXN)', 'number', '', true, 'Puedes escribir el monto en pesos.')}
      </div>
      <div class="funding-presets">
        <span>Montos rápidos</span>
        <div>${presets.map(v => `<button class="btn btn-outline small" type="button" data-quick-amount="${v}">+ $${v.toLocaleString('es-MX')}</button>`).join('')}</div>
      </div>
      <div class="funding-actions">
        <button class="btn btn-primary" type="submit" ${accounts ? '' : 'disabled'}>${icon('plus-circle')} Agregar saldo</button>
        <span class="muted funding-note">Operación de demostración · abono inmediato</span>
      </div>
    </form>
    <div id="funding-result"></div>
  </section>`;
}

function render() {
  if(state.page==='otp') { renderOtp(); return; }
  if(state.page==='conflicto') { renderConflict(); return; }
  if (!state.token) {
    if(state.page==='registro') { renderRegister().catch(showError); return; }
    if(state.page==='restablecer') { renderReset(); return; }
    renderLanding(); return;
  }
  if(state.page==='pagar') { app.innerHTML=renderPay();const amount=document.querySelector('#amount-input');amount.type='text';amount.inputMode='decimal';amount.dataset.amountInput='';amount.maxLength=13;amount.pattern='[0-9]{1,10}(\\.[0-9]{1,2})?';const money=document.createElement('span');money.className='money-control';money.innerHTML='<span class="money-prefix" aria-hidden="true">$</span>';amount.before(money);money.append(amount);return; }
  if(state.page==='historial') { app.innerHTML=renderHistory(); return; }
  if(state.page==='perfil') { app.innerHTML=renderProfile(); return; }
  if(state.page==='gestion' && isExec()) { app.innerHTML=renderAdmin(); return; }
  state.page='inicio'; app.innerHTML=renderHome(); loadHomeHistory().catch(()=>{});
}

async function loadSession(token) {
  renderAppSkeleton();
  const me=await api('/auth/me',{token}); state.profile=me.data;
  const [client,accounts,simAccounts,products,occupations]=await Promise.all([
    api('/api/v1/clientes/me',{token}),api('/api/v1/cuentas/me',{token}),
    api('/api/simulacion/cuentas',{token}),api('/api/simulacion/productos',{token}),api('/catalogos/ocupaciones'),
  ]);
  state.client=client.data; state.accounts=accounts.data || []; state.simAccounts=simAccounts.data || []; state.products=products.data || [];state.occupations=occupations.data||[];
  const balances=await Promise.all(state.simAccounts.map(async a=>{try{return [a.cuentaId,(await api(`/api/simulacion/cuentas/${a.cuentaId}/saldo`,{token})).data];}catch{return [a.cuentaId,null];}}));
  state.simBalances=Object.fromEntries(balances.filter(x=>x[1]));
  if (isExec()) loadAdminData(true).catch(() => {});
  render();
}

function renderAppSkeleton(){
  app.innerHTML=`<div class="app-skeleton" aria-label="Cargando tu cuenta" role="status"><aside><span class="skeleton-block brand"></span><span class="skeleton-block nav"></span><span class="skeleton-block nav"></span><span class="skeleton-block nav"></span><span class="skeleton-block nav"></span></aside><main><header><span class="skeleton-block short"></span></header><section><span class="skeleton-block eyebrow"></span><span class="skeleton-block title"></span><div class="skeleton-panels"><span class="skeleton-block panel"></span><span class="skeleton-block panel"></span></div><span class="skeleton-block section-title"></span><span class="skeleton-block row"></span><span class="skeleton-block row"></span></section></main></div>`;
}

async function loadAdminData(force = false) {
  if (!isExec() || (state.adminLoaded && !force)) return;
  state.adminLoading = true;
  if (state.page === 'gestion') render();
  try {
    const canClients = has('permisoConsultaClientes');
    const canUsers = canClients && (has('permisoGestionRoles') || has('permisoRestablecimiento'));
    const [clientsRes, usersRes] = await Promise.all([
      canClients ? api('/api/v1/clientes/buscar', { method: 'POST', token: state.token, body: {} }) : Promise.resolve({ data: [] }),
      canUsers ? api('/api/v1/usuarios/buscar', { method: 'POST', token: state.token, body: {} }) : Promise.resolve({ data: [] }),
    ]);
    state.allClients = clientsRes.data || [];
    state.allUsers = usersRes.data || [];
    state.searchClients = filterClientsList(state.allClients, state.clientQuery);
    state.searchUsers = filterUsersList(state.allUsers, state.userQuery);
    state.adminLoaded = true;
  } finally {
    state.adminLoading = false;
    if (state.page === 'gestion') render();
  }
}

async function loadHomeHistory() {
  const target=document.querySelector('#home-history'); if(!target)return;
  const result=await api('/api/simulacion/historial',{token:state.token});
  if(target.isConnected)target.innerHTML=historyRows(result.data.slice(0,4));
}

async function refreshBalance() {
  for(const account of state.simAccounts) state.simBalances[account.cuentaId]=(await api(`/api/simulacion/cuentas/${account.cuentaId}/saldo`,{token:state.token})).data;
  render(); toast('Saldo actualizado.');
}

function showError(error, targetId) {
  const target=targetId && document.getElementById(targetId);
  const message=/referencia simulada/i.test(error.message)?'La referencia de demostración debe tener el formato SIM seguido de 7 dígitos. Para una prueba exitosa usa SIM0000001.':error.message;
  if(target){target.textContent=message;target.classList.add('visible');}
  else toast(message,'error');
}

function setPage(page) {
  state.page = page;
  render();
  window.scrollTo({ top: 0, behavior: 'smooth' });
  if (page === 'historial' && state.token) loadHistory().catch(showError);
  if (page === 'gestion' && state.token && isExec()) loadAdminData(!state.adminLoaded).catch(showError);
}

function formBody(form) { return Object.fromEntries(new FormData(form).entries()); }

document.addEventListener('click', async event => {
  const passwordToggle=event.target.closest('[data-toggle-password]');
  if(passwordToggle){const input=passwordToggle.closest('.password-control')?.querySelector('input');if(!input)return;const show=input.type==='password';input.type=show?'text':'password';passwordToggle.setAttribute('aria-label',show?'Ocultar contraseña':'Mostrar contraseña');passwordToggle.setAttribute('aria-pressed',String(show));passwordToggle.querySelector('i').className=`bi bi-eye${show?'-slash':''}`;return;}
  const nextStep=event.target.closest('[data-register-next]');
  if(nextStep){const form=document.querySelector('#register-form');const current=Number(form.dataset.registerStep);const section=form.querySelector(`[data-register-step="${current}"]`);syncClaveInputs(form);const invalid=[...section.querySelectorAll('input,select')].find(control=>!control.checkValidity());if(invalid){invalid.reportValidity();return;}updateRegisterWizard(form,current+1);window.scrollTo({top:0,behavior:'smooth'});return;}
  const previousStep=event.target.closest('[data-register-prev]');
  if(previousStep){const form=document.querySelector('#register-form');updateRegisterWizard(form,Number(form.dataset.registerStep)-1);window.scrollTo({top:0,behavior:'smooth'});return;}
  const page=event.target.closest('[data-page]');
  if(page){event.preventDefault();const next=page.dataset.page;if(next==='gestion'&&!isExec())return;setPage(next);return;}
  const tab=event.target.closest('[data-tab]'); if(tab){state.adminTab=tab.dataset.tab;render();return;}
  const profileTab=event.target.closest('[data-profile-tab]'); if(profileTab){state.profileTab=profileTab.dataset.profileTab;render();return;}
  const ticketButton=event.target.closest('[data-ticket]'); if(ticketButton){try{state.ticket=(await api(`/api/simulacion/pagos/${ticketButton.dataset.ticket}/ticket`,{token:state.token})).data;showTicket();}catch(e){showError(e);}return;}
  const action=event.target.closest('[data-action]')?.dataset.action;
  if(action==='logout'){await logout();return;}
  if(action==='back-login'){state.otp=null;state.conflict=null;state.page='landing';render();return;}
  if(action==='resend-otp'){try{state.otp=(await api('/auth/otp/reenviar',{method:'POST',body:{desafioId:state.otp.desafioId}})).data;renderOtp();toast('Enviamos un código nuevo.');}catch(e){showError(e);}return;}
  if(action==='replace-session'){try{const data=state.conflict.datos;const r=await api('/auth/sesion/reemplazar',{method:'POST',body:{desafioId:data.desafioId,tokenConfirmacion:data.tokenConfirmacion,confirmarCierre:true}});state.token=r.data.accessToken;sessionStorage.setItem('gpago-token',state.token);state.conflict=null;state.otp=null;state.page='inicio';await loadSession(state.token);}catch(e){showError(e);}return;}
  if(action==='refresh-balance'){refreshBalance().catch(showError);return;}
  if(action==='refresh-history'){await loadHistory();return;}
  if(action==='refresh-admin'){await loadAdminData(true);toast('Listado actualizado.');return;}
  const clearFilter=event.target.closest('[data-clear-filter]')?.dataset.clearFilter;
  if(clearFilter==='clients'){state.clientQuery='';state.clientStatus='all';state.clientSort='name-asc';state.clientPage=1;state.searchClients=filterClientsList(state.allClients);render();return;}
  if(clearFilter==='users'){state.userQuery='';state.userRoleFilter='all';state.userSort='name-asc';state.userPage=1;state.searchUsers=filterUsersList(state.allUsers);render();return;}
  const pageMore=event.target.closest('[data-page-more]')?.dataset.pageMore;
  if(pageMore==='clients'){state.clientPage=1;state.clientPageSize=state.clientPageSize===5?10:state.clientPageSize+10;updateAdminSectionDom('clients');return;}
  if(pageMore==='users'){state.userPage=1;state.userPageSize=state.userPageSize===5?10:state.userPageSize+10;updateAdminSectionDom('users');return;}
  const pageLess=event.target.closest('[data-page-less]')?.dataset.pageLess;
  if(pageLess==='clients'){state.clientPage=1;state.clientPageSize=state.clientPageSize===0||state.clientPageSize>20?10:state.clientPageSize>10?state.clientPageSize-10:5;updateAdminSectionDom('clients');return;}
  if(pageLess==='users'){state.userPage=1;state.userPageSize=state.userPageSize===0||state.userPageSize>20?10:state.userPageSize>10?state.userPageSize-10:5;updateAdminSectionDom('users');return;}
  const pagePrev=event.target.closest('[data-page-prev]')?.dataset.pagePrev;
  if(pagePrev==='clients'){state.clientPage=Math.max(1,state.clientPage-1);updateAdminSectionDom('clients');return;}
  if(pagePrev==='users'){state.userPage=Math.max(1,state.userPage-1);updateAdminSectionDom('users');return;}
  const pageNext=event.target.closest('[data-page-next]')?.dataset.pageNext;
  if(pageNext==='clients'){state.clientPage+=1;updateAdminSectionDom('clients');return;}
  if(pageNext==='users'){state.userPage+=1;updateAdminSectionDom('users');return;}
  const id=event.target.closest('[data-client-toggle]')?.dataset.clientToggle;
  if(id){const button=event.target.closest('[data-client-toggle]');const active=button.dataset.active==='true';try{await api(`/api/v1/clientes/${active?'baja':'reactivar'}`,{method:active?'DELETE':'POST',token:state.token,body:{id:Number(id)}});toast(active?'Cliente desactivado.':'Cliente reactivado.');await loadAdminData(true);}catch(e){showError(e);}return;}
  const fundId=event.target.closest('[data-open-funding]')?.dataset.openFunding;
  if(fundId){state.adminTab='fondeo';state.selectedFundingAccountId=fundId;render();return;}
  const quickAmount=event.target.closest('[data-quick-amount]')?.dataset.quickAmount;
  if(quickAmount){const input=document.querySelector('#funding-form [name="monto"]');if(input){input.value=quickAmount;input.focus();}return;}
  const resetId=event.target.closest('[data-exec-reset]')?.dataset.execReset;
  if(resetId){try{await api('/api/v1/usuarios/restablecimiento',{method:'POST',token:state.token,body:{usuarioId:Number(resetId)}});toast('Instrucciones enviadas al correo del usuario.');}catch(e){showError(e);}return;}
  if(event.target.closest('[data-close-modal]')){document.querySelector('.modal-backdrop')?.remove();}
});

document.addEventListener('change', event => {
  if(event.target.matches('[data-role-select]')){const client=event.target.value==='CLIENTE';for(const input of event.target.form.querySelectorAll('[data-role-permission]')){input.disabled=client;if(client)input.checked=false;}}
  if(event.target.id==='product-choice'){
    const product=state.products[Number(event.target.value)];
    const label=document.querySelector('#destination-label'); const input=document.querySelector('#destination-input'); const amount=document.querySelector('#amount-input');
    if(product){const phone=product.destino==='TELEFONO';label.textContent=phone?'Número de teléfono':'Referencia del recibo o contrato';input.placeholder=phone?'10 dígitos sin espacios':'SIM0000001';input.pattern=phone?'[0-9]{10}':'SIM[0-9]{7}';input.maxLength=10;document.querySelector('#destination-help').textContent=phone?'Es el número de 10 dígitos al que se aplicará la recarga ficticia.':'En un pago real, copia el número de tu recibo o contrato (suele estar junto al importe o al código de barras). En esta demostración usa SIM0000001; no necesitas un recibo real.';if(product.montoMinimo===product.montoMaximo)amount.value=product.montoMinimo;const fixed=product.montoFijo!=null;const range=fixed?`Importe fijo · ${mxn(product.montoFijo)}`:`De ${mxn(product.montoMinimo)} a ${mxn(product.montoMaximo)}`;document.querySelector('#product-preview').innerHTML=`<span class="product-preview-icon">${icon(product.categoria==='TELEFONÍA'?'phone':'receipt')}</span><div><span class="product-category">${esc(product.categoria || 'SERVICIO')}</span><b>${esc(product.nombre)}</b><p>${esc(product.descripcion || 'Consulta los datos de este servicio antes de pagar.')}</p><small>${range} · ${product.disponible?'Disponible para demostración':'No disponible'}</small></div>`;}
  }
});

document.addEventListener('click', async event => {
  if(event.target.id==='postal-search'){
    const cp=document.querySelector('[name="codigoPostal"]')?.value;
    if(!/^[0-9]{5}$/.test(cp||'')){toast('Escribe un código postal de cinco dígitos.','error');return;}
    try{const result=await api('/catalogos/codigos-postales/consultar',{method:'POST',body:{codigoPostal:cp}});const selectEl=document.querySelector('#settlement-select');state.postalOptions=result.data;selectEl.innerHTML='<option value="">Elige una colonia</option>'+result.data.map(o=>`<option value="${o.id}">${esc(o.colonia)} · ${esc(o.municipio)}, ${esc(o.estado)}</option>`).join('');if(!result.data.length)toast('No encontramos asentamientos para ese código postal.','error');}catch(e){showError(e);}
  }
});

function updateAdminSectionDom(kind) {
  if (kind === 'clients') {
    const filtered = filterClientsList(state.allClients);
    state.searchClients = filtered;
    const meta = paginateList(filtered, state.clientPage, state.clientPageSize);
    state.clientPage = meta.page;
    const listEl = document.querySelector('#admin-clients-list');
    const countEl = document.querySelector('#admin-clients-count');
    const pagEl = document.querySelector('#admin-clients-pagination');
    const clearBtn = document.querySelector('[data-clear-filter="clients"]');
    const hasFilters = Boolean(state.clientQuery || state.clientStatus !== 'all' || state.clientSort !== 'name-asc');
    if (listEl) listEl.innerHTML = clientRowsMarkup(meta.items, state.clientQuery);
    if (countEl) countEl.textContent = `${filtered.length} de ${state.allClients.length}`;
    if (pagEl) pagEl.innerHTML = paginationMarkup('clients', meta);
    if (clearBtn) clearBtn.hidden = !hasFilters;
    return;
  }
  const filtered = filterUsersList(state.allUsers);
  state.searchUsers = filtered;
  const meta = paginateList(filtered, state.userPage, state.userPageSize);
  state.userPage = meta.page;
  const listEl = document.querySelector('#admin-users-list');
  const countEl = document.querySelector('#admin-users-count');
  const pagEl = document.querySelector('#admin-users-pagination');
  const clearBtn = document.querySelector('[data-clear-filter="users"]');
  const hasFilters = Boolean(state.userQuery || state.userRoleFilter !== 'all' || state.userSort !== 'name-asc');
  if (listEl) listEl.innerHTML = userRowsMarkup(meta.items, state.userQuery);
  if (countEl) countEl.textContent = `${filtered.length} de ${state.allUsers.length}`;
  if (pagEl) pagEl.innerHTML = paginationMarkup('users', meta);
  if (clearBtn) clearBtn.hidden = !hasFilters;
}

for(const eventName of ['input','change'])document.addEventListener(eventName,event=>{
  const filter=event.target.dataset?.filter;
  if(filter==='person')event.target.value=event.target.value.replace(/[^\p{L} .'-]/gu,'');
  if(filter==='company')event.target.value=event.target.value.replace(/[^\p{L}\p{N} .,'&()/-]/gu,'');
  const numeric=event.target.dataset?.numeric;
  if(numeric){
    const before=event.target.value;
    if(numeric==='integer')event.target.value=before.replace(/\D/g,'');
    else {const cleaned=before.replace(/[^0-9.]/g,'');const dot=cleaned.indexOf('.');event.target.value=dot<0?cleaned:cleaned.slice(0,dot+1)+cleaned.slice(dot+1).replace(/\./g,'').slice(0,2);}
  }
  if(event.target.id==='destination-input'&&event.target.pattern==='[0-9]{10}')event.target.value=event.target.value.replace(/\D/g,'').slice(0,10);
  if(event.target.hasAttribute('data-amount-input')){
    const cleaned=event.target.value.replace(/[^0-9.]/g,'');const dot=cleaned.indexOf('.');event.target.value=dot<0?cleaned:cleaned.slice(0,dot+1)+cleaned.slice(dot+1).replace(/\./g,'').slice(0,2);
  }
  const adminFilter=event.target.dataset?.adminFilter;
  if(adminFilter==='clients'){
    state.clientQuery=event.target.value;
    state.clientPage=1;
    updateAdminSectionDom('clients');
    return;
  }
  if(adminFilter==='users'){
    state.userQuery=event.target.value;
    state.userPage=1;
    updateAdminSectionDom('users');
    return;
  }
  if(event.target.dataset?.adminStatus==='clients'){state.clientStatus=event.target.value;state.clientPage=1;updateAdminSectionDom('clients');return;}
  if(event.target.dataset?.adminRole==='users'){state.userRoleFilter=event.target.value;state.userPage=1;updateAdminSectionDom('users');return;}
  if(event.target.dataset?.adminSort==='clients'){state.clientSort=event.target.value;state.clientPage=1;updateAdminSectionDom('clients');return;}
  if(event.target.dataset?.adminSort==='users'){state.userSort=event.target.value;state.userPage=1;updateAdminSectionDom('users');return;}
  if(event.target.dataset?.pageSize==='clients'){state.clientPageSize=Number(event.target.value);state.clientPage=1;updateAdminSectionDom('clients');return;}
  if(event.target.dataset?.pageSize==='users'){state.userPageSize=Number(event.target.value);state.userPage=1;updateAdminSectionDom('users');return;}
  const form=event.target.closest?.('#register-form');
  if(form){
    if(event.target.name==='curp'||event.target.name==='rfc'){
      form.dataset[`${event.target.name}Edited`]='true';
      event.target.value=event.target.value.toUpperCase();
    }else syncClaveInputs(form);
  }
});

document.addEventListener('submit', async event => {
  const form=event.target;event.preventDefault();
  const invalidControl=form.id==='register-form'?null:[...form.querySelectorAll('input,select,textarea')].find(control=>!control.checkValidity());
  if(invalidControl){invalidControl.reportValidity();return;}
  const submitButton=form.querySelector('button[type="submit"]');
  const originalButton=submitButton?.innerHTML;
  if(submitButton){submitButton.disabled=true;submitButton.innerHTML=`<span class="button-spinner" aria-hidden="true"></span> Procesando…`;}
  try {
    if(form.id==='register-form'){
      syncClaveInputs(form);
      if(form.querySelector('[name="curp"]').value.length!==18||form.querySelector('[name="rfc"]').value.length!==13){toast('La CURP debe tener 18 caracteres y el RFC 13. Revisa los datos finales.','error');return;}
      const invalid=[...form.querySelectorAll('input,select')].find(control=>!control.checkValidity());
      if(invalid){const section=invalid.closest('[data-register-step]');updateRegisterWizard(form,Number(section.dataset.registerStep));invalid.reportValidity();return;}
    }
    if(form.id==='login-form'){
      document.querySelector('#login-error').textContent='';
      const body=formBody(form);body.plataforma='WEB';
      state.otp=(await api('/auth/login',{method:'POST',body})).data;state.page='otp';render();return;
    }
    if(form.id==='otp-form'){
      const body=formBody(form);body.desafioId=state.otp.desafioId;body.plataforma=state.otp.plataforma;
      try{const r=await api('/auth/otp/verificar',{method:'POST',body});state.token=r.data.accessToken;sessionStorage.setItem('gpago-token',state.token);state.otp=null;state.page='inicio';await loadSession(state.token);}
      catch(error){if(error.status===409){state.conflict=error.data;state.page='conflicto';render();}else showError(error,'otp-error');}
      return;
    }
    if(form.id==='register-form'){
      const raw=formBody(form);const domicilio={calle:raw.calle,numeroExterior:raw.numeroExterior,numeroInterior:raw.numeroInterior||null,codigoPostal:raw.codigoPostal,asentamientoId:Number(raw.asentamientoId),paisId:Number(raw.paisId)};
      const body={nombre:raw.nombre,segundoNombre:raw.segundoNombre||null,apellidoPaterno:raw.apellidoPaterno,apellidoMaterno:raw.apellidoMaterno,fechaNacimiento:raw.fechaNacimiento,entidadNacimiento:raw.entidadNacimiento,curp:raw.curp.toUpperCase(),rfc:raw.rfc.toUpperCase(),sexoId:Number(raw.sexoId),nacionalidadId:Number(raw.nacionalidadId),estadoCivilId:Number(raw.estadoCivilId),correo:raw.correo,telefonoMovil:raw.telefonoMovil,telefonoAlternativo:raw.telefonoAlternativo||null,ocupacion:raw.ocupacion,empresa:raw.empresa,ingresoMensual:Number(raw.ingresoMensual),rawPassword:raw.rawPassword,domicilio};
      await api('/api/v1/clientes/registro',{method:'POST',body});toast('Cuenta creada. Ya puedes iniciar sesión.');state.page='landing';render();return;
    }
    if(form.id==='reset-request-form'){await api('/auth/restablecimiento/solicitar',{method:'POST',body:formBody(form)});toast('Si el correo está registrado, recibirás instrucciones.');return;}
    if(form.id==='reset-complete-form'){await api('/auth/restablecimiento/completar',{method:'POST',body:formBody(form)});toast('Contraseña actualizada. Ya puedes iniciar sesión.');state.page='landing';render();return;}
    if(form.id==='pay-form'){
      const raw=formBody(form);const product=state.products[Number(raw.productKey)];
      const idempotency=`web-${crypto.randomUUID()}`;
      const created=await api('/api/simulacion/pagos',{method:'POST',token:state.token,headers:{'Idempotency-Key':idempotency},body:{cuentaId:Number(raw.cuentaId),idServicio:product.idServicio,idProducto:product.idProducto,destino:raw.destino,monto:Number(raw.monto),escenario:'EXITO'}});
      state.payment=created.data;const processed=await api(`/api/simulacion/pagos/${created.data.id}/procesar`,{method:'POST',token:state.token});state.payment=processed.data;renderPaymentResult();await refreshDataAfterPayment();return;
    }
    if(form.id==='profile-personal-form'||form.id==='profile-address-form'){
      const raw=formBody(form);const c=state.client||{};const d=c.domicilio||{};
      const personal=form.id==='profile-personal-form';
      const allowed=personal
        ? ['nombre','apellidoPaterno','apellidoMaterno','correo','telefonoMovil','telefonoAlternativo','ocupacion','empresa']
        : ['calle','numeroExterior','codigoPostal'];
      const changes={};for(const k of allowed){if(k in raw)changes[k]=raw[k];}
      if(!personal){changes.paisId=Number(raw.paisId||d.paisId||1);changes.asentamientoId=d.asentamientoId;}
      await api('/api/v1/clientes/actualizar',{method:'PUT',token:state.token,body:{version:state.client.version,busqueda:{id:state.client.id},cambios:changes}});await loadSession(state.token);toast('Perfil actualizado.');return;
    }
    if(form.id==='password-form'){await api('/api/v1/usuarios/cambiar-password',{method:'PUT',token:state.token,body:{correo:state.profile.correo,nuevaPassword:formBody(form).nuevaPassword}});toast('Contraseña actualizada. Inicia sesión de nuevo.');await logout();return;}
    if(form.id==='client-search-form'){await searchClients(formBody(form).q);return;}
    if(form.id==='user-search-form'){await searchUsers(formBody(form).q);return;}
    if(form.matches('[data-role-form]')){const raw=formBody(form);const body={usuarioId:Number(raw.usuarioId),rol:raw.rol,permisoEdicionClientes:form.elements.permisoEdicionClientes.checked,permisoHistorialAjeno:form.elements.permisoHistorialAjeno.checked,permisoConsultaClientes:form.elements.permisoConsultaClientes.checked,permisoRestablecimiento:form.elements.permisoRestablecimiento.checked,permisoGestionRoles:form.elements.permisoGestionRoles.checked,permisoFondeoDemo:form.elements.permisoFondeoDemo.checked};await api('/api/v1/usuarios/gestionar-rol',{method:'POST',token:state.token,body});toast('Permisos actualizados; el usuario debe volver a iniciar sesión.');await loadAdminData(true);return;}
    if(form.id==='funding-form'){
      const raw=formBody(form),target=document.querySelector('#funding-result');
      const amount=Number(raw.monto);
      if(!raw.cuentaId||!Number.isFinite(amount)||amount<=0){
        const message='Selecciona una cuenta y escribe un monto mayor que cero.';
        target.innerHTML=`<div class="funding-error" role="alert">${icon('exclamation-circle')}${esc(message)}</div>`;
        toast(message,'error');return;
      }
      const controls=[...form.querySelectorAll('input,select,button')];
      const priorDisabled=controls.map(control=>control.disabled);
      controls.forEach(control=>{control.disabled=true;});
      target.innerHTML=`<div class="funding-pending" role="status"><span class="button-spinner" aria-hidden="true"></span> Agregando saldo…</div>`;
      try{
        const result=await api(`/api/simulacion/ejecutivo/cuentas/${raw.cuentaId}/fondear`,{method:'POST',token:state.token,body:{monto:amount}});
        const message=`¡Listo! Se agregaron ${mxn(amount)}. Saldo disponible: ${mxn(result.data.disponible)}.`;
        target.innerHTML=`<div class="success-panel" role="status"><b>${icon('check-circle')} Saldo agregado</b><span>${esc(message)}</span></div>`;
        form.elements.monto.value='';
        toast('Saldo agregado correctamente.');
      }catch(_){
        const message='No se pudo agregar el saldo. Inténtalo más tarde.';
        target.innerHTML=`<div class="funding-error" role="alert">${icon('x-circle')}<span>${message}</span></div>`;
        toast(message,'error');
      }finally{
        controls.forEach((control,index)=>{if(control.isConnected)control.disabled=priorDisabled[index];});
      }
      return;
    }
  } catch(error) { showError(error, form.id==='login-form'?'login-error':form.id==='register-form'?'register-error':undefined); }
  finally { if(submitButton?.isConnected){submitButton.disabled=false;submitButton.innerHTML=originalButton;} }
});

async function searchClients(query = ''){
  const q = String(query || '').trim();
  state.clientQuery = q;
  state.clientPage = 1;
  const result = await api('/api/v1/clientes/buscar', { method: 'POST', token: state.token, body: {} });
  state.allClients = result.data || [];
  state.searchClients = filterClientsList(state.allClients);
  state.selectedFundingAccountId = '';
  render();
}
async function searchUsers(query = ''){
  const q = String(query || '').trim();
  state.userQuery = q;
  state.userPage = 1;
  const result = await api('/api/v1/usuarios/buscar', { method: 'POST', token: state.token, body: {} });
  state.allUsers = result.data || [];
  state.searchUsers = filterUsersList(state.allUsers);
  render();
}
async function loadHistory(){const result=await api('/api/simulacion/historial',{token:state.token});state.history=result.data;render();}
async function refreshDataAfterPayment(){for(const a of state.simAccounts)state.simBalances[a.cuentaId]=(await api(`/api/simulacion/cuentas/${a.cuentaId}/saldo`,{token:state.token})).data;}
function renderPaymentResult(){
  const target=document.querySelector('#payment-result');if(!target)return;
  const p=state.payment;
  const title=p.estado==='CAPTURADO'?'Operación confirmada':p.estado==='FALLIDO'?'Operación rechazada':'Resultado pendiente';
  const message=p.estado==='CAPTURADO'?'El pago de demostración quedó confirmado. No se generó un cargo bancario.':p.estado==='FALLIDO'?'La operación de demostración fue rechazada. No se generó un cargo bancario.':'Aún no se conoce el resultado de demostración. El saldo ficticio permanece reservado mientras se consulta.';
  target.innerHTML=`<div class="result-backdrop"><section class="result-card ${p.estado==='CAPTURADO'?'approved':p.estado==='FALLIDO'?'rejected':'waiting'}"><button class="modal-close" data-close-modal aria-label="Cerrar">${icon('x-lg')}</button><div class="result-mark">${statusIcon(p.estado)}</div><div class="mini-kicker">RESULTADO DE DEMOSTRACIÓN</div><h2>${title}</h2><p>${message}</p><dl><div><dt>Monto</dt><dd>${mxn(p.monto)}</dd></div><div><dt>Servicio</dt><dd>${esc(p.nombreProducto || `${p.idServicio} · ${p.idProducto}`)}</dd></div><div class="ticket-legend"><dt>Leyenda del producto</dt><dd>${esc(p.leyendaProducto || 'Sin leyenda registrada para este producto.')}</dd></div>${p.referenciaInternaUpc?`<div><dt>Referencia interna (UPC)</dt><dd class="mono">${esc(p.referenciaInternaUpc)}</dd></div>`:''}<div><dt>Referencia</dt><dd>${esc(p.destinoEnmascarado)}</dd></div><div><dt>Folio de operación</dt><dd class="mono">${esc(p.id)}</dd></div></dl>${p.estado==='UNKNOWN'?`<button class="btn btn-primary full" data-reconcile="${esc(p.id)}">Consultar estado ${icon('arrow-clockwise')}</button>`:`<button class="btn btn-outline full" data-ticket="${esc(p.id)}">Ver constancia ${icon('arrow-right')}</button>`}</section></div>`;
}
function showTicket(){
  const t=state.ticket;if(!t)return;
  document.body.insertAdjacentHTML('beforeend',`<div class="modal-backdrop" data-close-modal><section class="ticket-modal" data-modal><div class="ticket-top"><span class="brand-mark">G<span>·</span></span><span>GPAGO · OPERACIÓN DE DEMOSTRACIÓN</span></div><div class="ticket-status">${statusIcon(t.resultado)}&nbsp; ${statusLabel(t.resultado)}</div><h2>Constancia de operación</h2><p class="muted">${formatDate(t.creadoEn)}</p><div class="ticket-amount">${mxn(t.monto)}</div><dl><div><dt>Servicio</dt><dd>${esc(t.nombreProducto || `${t.idServicio} · ${t.idProducto}`)}</dd></div><div><dt>Destino</dt><dd>${esc(t.destinoEnmascarado)}</dd></div><div><dt>Referencia interna (UPC)</dt><dd class="mono">${esc(t.referenciaInternaUpc || 'No disponible')}</dd></div><div class="ticket-legend"><dt>Leyenda del producto</dt><dd>${esc(t.leyendaProducto || 'Sin leyenda registrada para este producto.')}</dd></div><div><dt>Folio de operación</dt><dd class="mono">${esc(t.folio)}</dd></div></dl><div class="ticket-disclaimer">Esta constancia corresponde a una operación ficticia. No acredita un pago real ni un cargo bancario.</div><button class="btn btn-primary full" data-close-modal>Cerrar constancia ${icon('x-lg')}</button></section></div>`);
}

document.addEventListener('click',async event=>{const reconcile=event.target.closest('[data-reconcile]');if(!reconcile)return;try{state.payment=(await api(`/api/simulacion/pagos/${reconcile.dataset.reconcile}/conciliar`,{method:'POST',token:state.token})).data;renderPaymentResult();await refreshDataAfterPayment();}catch(e){showError(e);}});

async function logout(){try{if(state.token)await api('/auth/logout',{method:'POST',token:state.token});}catch{}sessionStorage.removeItem('gpago-token');state.token=null;state.profile=null;state.client=null;state.accounts=[];state.simAccounts=[];state.allClients=[];state.allUsers=[];state.searchClients=[];state.searchUsers=[];state.clientQuery='';state.userQuery='';state.clientStatus='all';state.clientSort='name-asc';state.clientPage=1;state.clientPageSize=10;state.userRoleFilter='all';state.userSort='name-asc';state.userPage=1;state.userPageSize=10;state.adminLoaded=false;state.page='landing';state.conflict=null;render();}

window.addEventListener('hashchange',()=>{const route=location.hash.slice(1);if(['inicio','pagar','historial','perfil','gestion'].includes(route))setPage(route);});
if(state.token){loadSession(state.token).catch(async()=>{sessionStorage.removeItem('gpago-token');state.token=null;renderLanding();});}else renderLanding();
