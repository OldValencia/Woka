const ZOOM_PRESETS=[['Fit','free'],['Fill','crop'],['Actual','image']];
let viewerZoom=null;
let editorZoomPreset='Fit';
let zoomMetrics;

function measureZoom(width,height,ratio,fitWidth){
  const item=currentMedia();
  const nativeWidth=item.dimensions?.[0]??(state.portrait?3024:4032);
  const fit=fitWidth/nativeWidth*100;
  const fill=Math.max(width,height*ratio)/nativeWidth*100;
  const opening=viewerMode?openingSizeOf(item):{preset:'Fit',enlarge:true};
  const cap=percent=>opening.enlarge?percent:Math.min(100,percent);
  const presets={Fit:cap(fit),Fill:cap(fill),Actual:100};
  const min=viewerMode?Math.max(1,Math.floor(Math.min(fit/10,100))):Math.min(fit,100);
  const max=Math.max(100,fill,Math.min(6400,Math.max(800,fit*10)));
  const choice=viewerZoom??opening.preset;
  const percent=viewerMode?(presets[choice]??choice):fit*state.zoom;
  const selected=viewerMode?choice:Math.abs(presets[editorZoomPreset]-percent)<1?editorZoomPreset:null;
  zoomMetrics={presets,min,max,percent,selected,defaultPreset:opening.preset,fit};
  if(viewerMode)$('#picture').style.transform=`scale(${percent/fit})`;
  const label=`${Math.round(percent)}%`;
  $('#size-percent').textContent=typeof selected==='string'?`${selected} · ${label}`:label;
  syncZoomMenu();
}

function zoomFraction(percent){
  const {min,max}=zoomMetrics;
  return clamp(Math.log(percent/min)/Math.log(max/min),0,1);
}

function setZoom(choice){
  if(viewerMode){
    viewerZoom=typeof choice==='number'?clamp(choice,zoomMetrics.min,zoomMetrics.max):choice;
    measurePicture();
  }else{
    const percent=zoomMetrics.presets[choice]??choice;
    editorZoomPreset=typeof choice==='string'?choice:null;
    state.zoom=Math.max(1,clamp(percent,zoomMetrics.min,zoomMetrics.max)/zoomMetrics.fit);
    if(typeof choice==='string')pan={x:0,y:0};
    updatePicture();
  }
}

function syncZoomMenu(){
  const slider=$('#chrome-zoom');
  if(!slider||popoverAnchor?.id!=='size-menu')return;
  const {presets,percent,selected,defaultPreset}=zoomMetrics;
  slider.value=zoomFraction(percent);
  slider.setAttribute('aria-valuetext',`${Math.round(percent)}%`);
  $('.zoom-track').style.setProperty('--zoom-fill',`${zoomFraction(percent)*100}%`);
  for(const row of document.querySelectorAll('[data-zoom-preset]')){
    const preset=row.dataset.zoomPreset;
    row.setAttribute('aria-pressed',preset===selected);
    row.querySelector('.zoom-value').textContent=`${Math.round(presets[preset])}%`;
  }
  for(const marker of document.querySelectorAll('[data-zoom-marker]')){
    const preset=marker.dataset.zoomMarker;
    marker.style.left=`${zoomFraction(presets[preset])*100}%`;
    marker.classList.toggle('opening',preset===defaultPreset);
  }
  const input=$('#zoom-percent-input');
  if(document.activeElement!==input)input.value=Math.round(percent);
  $('#zoom-reset').disabled=selected===defaultPreset;
}

function openZoomMenu(){
  measurePicture();
  const rows=ZOOM_PRESETS.map(([preset,glyph])=>`<button class="zoom-preset" data-zoom-preset="${preset}" aria-pressed="false">${icon(glyph)}<span>${preset}</span><span class="zoom-value"></span></button>`).join('');
  const markers=ZOOM_PRESETS.map(([preset])=>`<i data-zoom-marker="${preset}"></i>`).join('');
  chromePopover($('#size-menu'),'Image size',`${rows}
    <div class="zoom-track"><div class="zoom-rail" aria-hidden="true">${markers}</div><input id="chrome-zoom" type="range" min="0" max="1" step="0.001" aria-label="Zoom level"></div>
    <div class="zoom-footer"><label class="zoom-percent-field"><input id="zoom-percent-input" inputmode="numeric" maxlength="4" aria-label="Zoom percentage"><span>%</span></label><button id="zoom-reset">Reset</button></div>`);
  syncZoomMenu();
}

function initZoom(){
  const popover=$('#chrome-popover');
  let pointerOnTrack=false;
  $('#size-menu').onclick=openZoomMenu;
  $('#pill-minus').onclick=()=>setZoom(Math.round(zoomMetrics.percent/1.1));
  $('#pill-plus').onclick=()=>setZoom(Math.round(zoomMetrics.percent*1.1));
  popover.addEventListener('pointerdown',event=>{pointerOnTrack=event.target.id==='chrome-zoom';});
  const endDrag=()=>{pointerOnTrack=false;};
  document.addEventListener('pointerup',endDrag);
  document.addEventListener('pointercancel',endDrag);
  popover.addEventListener('click',event=>{
    const preset=event.target.closest('[data-zoom-preset]')?.dataset.zoomPreset;
    if(preset){setZoom(preset);closeChromePopover();$('#size-menu').focus();return;}
    if(event.target.id==='zoom-reset')setZoom(zoomMetrics.defaultPreset);
  });
  popover.addEventListener('input',event=>{
    const input=event.target;
    if(input.id==='chrome-zoom'){
      const {min,max,presets,defaultPreset}=zoomMetrics;
      const fraction=Number(input.value);
      const distance=Math.abs(fraction-zoomFraction(presets[defaultPreset]))*(input.clientWidth-12);
      setZoom(pointerOnTrack&&distance<=6?defaultPreset:Math.round(min*Math.pow(max/min,fraction)));
    }
    if(input.id==='zoom-percent-input'){
      input.value=input.value.replace(/\D/g,'');
      const percent=Number(input.value);
      if(percent>=zoomMetrics.min&&percent<=zoomMetrics.max)setZoom(percent);
    }
  });
  popover.addEventListener('focusout',event=>{
    if(event.target.id==='zoom-percent-input')event.target.value=Math.round(zoomMetrics.percent);
  });
  popover.addEventListener('keydown',event=>{
    if(event.target.id==='chrome-zoom'){
      const direction={ArrowLeft:-1,ArrowDown:-1,ArrowRight:1,ArrowUp:1}[event.key];
      if(direction){
        event.preventDefault();
        setZoom(Math.round(zoomMetrics.percent)+direction);
      }
    }
    if(event.target.id==='zoom-percent-input'&&event.key==='Enter'){
      event.preventDefault();closeChromePopover();$('#size-menu').focus();
    }
  });
  popover.addEventListener('contextmenu',event=>{
    if(event.target.id==='chrome-zoom'){event.preventDefault();setZoom(zoomMetrics.defaultPreset);}
  });
}
