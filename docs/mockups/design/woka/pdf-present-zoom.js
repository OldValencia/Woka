/* 1.1.2: zoom in a presentation — the behaviour is described in pdf-additions.js. The sizes are the
   viewer's presets for one page on the whole screen: Fit shows the page whole, Fill fills the screen's
   width with it, Actual is its printed size; a percentage is of Actual, as in the viewer. */
const PRESENT_ZOOM_MIN=10,PRESENT_ZOOM_MAX=800;
function presentSizes(){
  const layer=$('#pdf-present'),ratio=PAGE_POINTS[0]/PAGE_POINTS[1];
  return {Fit:Math.min(layer.clientWidth,layer.clientHeight*ratio),Fill:layer.clientWidth,Actual:ACTUAL_WIDTH};
}
const presentChoice=()=>pdf.presentZoom??'Fit';
function presentWidth(){const choice=presentChoice();return presentSizes()[choice]??ACTUAL_WIDTH*choice/100;}
const presentPercent=()=>Math.round(presentWidth()/ACTUAL_WIDTH*100);
function presentLabel(){const choice=presentChoice();return typeof choice==='string'?`${choice} · ${presentPercent()}%`:`${presentPercent()}%`;}
/* Sizes the page and the label without drawing the layer again, so an open menu stays anchored. */
function applyPresentZoom(){
  const layer=$('#pdf-present'),page=layer.querySelector('.pdf-present-page');if(!page)return;
  const width=presentWidth(),height=width*PAGE_POINTS[1]/PAGE_POINTS[0];
  page.style.width=`${width}px`;
  layer.classList.toggle('zoomed',width>layer.clientWidth+1||height>layer.clientHeight+1);
  const label=layer.querySelector('.pdf-present-size span');if(label)label.textContent=presentLabel();
  syncPresentMenu();
}
function setPresentZoom(choice){
  pdf.presentZoom=typeof choice==='number'?Math.min(PRESENT_ZOOM_MAX,Math.max(PRESENT_ZOOM_MIN,choice)):choice;
  applyPresentZoom();
}
const presentFraction=percent=>Math.log(percent/PRESENT_ZOOM_MIN)/Math.log(PRESENT_ZOOM_MAX/PRESENT_ZOOM_MIN);
function syncPresentMenu(){
  const slider=$('#present-zoom');if(!slider)return;
  const sizes=presentSizes(),choice=presentChoice();
  slider.value=presentFraction(presentPercent());
  $('#chrome-popover .zoom-track').style.setProperty('--zoom-fill',`${presentFraction(presentPercent())*100}%`);
  for(const row of document.querySelectorAll('[data-present-preset]')){
    row.setAttribute('aria-pressed',row.dataset.presentPreset===choice);
    row.querySelector('.zoom-value').textContent=`${Math.round(sizes[row.dataset.presentPreset]/ACTUAL_WIDTH*100)}%`;
  }
  for(const marker of document.querySelectorAll('[data-present-marker]'))marker.style.left=`${presentFraction(sizes[marker.dataset.presentMarker]/ACTUAL_WIDTH*100)*100}%`;
  const input=$('#present-zoom-input');if(document.activeElement!==input)input.value=presentPercent();
  $('#present-zoom-reset').disabled=choice==='Fit';
}
function openPresentZoomMenu(anchor){
  const rows=ZOOM_PRESETS.map(([preset,glyph])=>`<button class="zoom-preset" data-present-preset="${preset}" aria-pressed="false">${icon(glyph)}<span>${preset}</span><span class="zoom-value"></span></button>`).join('');
  const markers=ZOOM_PRESETS.map(([preset])=>`<i data-present-marker="${preset}"></i>`).join('');
  const content=`${rows}<div class="zoom-track"><div class="zoom-rail" aria-hidden="true">${markers}</div><input id="present-zoom" type="range" min="0" max="1" step="0.001" aria-label="Zoom level"></div>
    <div class="zoom-footer"><label class="zoom-percent-field"><input id="present-zoom-input" inputmode="numeric" maxlength="4" aria-label="Zoom percentage"><span>%</span></label><button id="present-zoom-reset">Reset</button></div>`;
  chromePopover(anchor,'Page size',content);
  const popover=$('#chrome-popover');
  if(popover.hidden)return;
  popover.classList.add('zoom-popover','over-present');popover.innerHTML=content;
  const rect=anchor.getBoundingClientRect(),box=popover.getBoundingClientRect();
  popover.style.left=`${rect.left+rect.width/2-box.width/2}px`;popover.style.top=`${rect.top-box.height-8}px`;
  syncPresentMenu();
}
const zoomRenderPresent=renderPresent;
renderPresent=function(){
  zoomRenderPresent();
  const layer=$('#pdf-present');if(layer.hidden)return;
  layer.querySelector('.pdf-present-divider').insertAdjacentHTML('beforebegin',`<span class="pdf-present-divider"></span><button class="icon-button" data-present-zoom="out" aria-label="Zoom out">−</button><button class="pdf-present-size" data-present-zoom="menu" aria-haspopup="dialog" aria-expanded="false"><span></span><span class="down-chevron">⌄</span></button><button class="icon-button" data-present-zoom="in" aria-label="Zoom in">+</button>`);
  applyPresentZoom();layer.scrollTop=0;
};
const zoomPresent=present;
present=function(on){if(!on){pdf.presentZoom='Fit';closeChromePopover();}zoomPresent(on);};
const zoomShowControls=showPresentControls;
showPresentControls=function(ms){zoomShowControls(popoverAnchor?.closest?.('#pdf-present')?0:ms);};
Object.assign(PDF_SCENES,{'pdf-present-zoom':()=>showPdf('report',{page:4,present:true,holdLabel:true,presentZoom:'Fill',scene:'pdf-present-zoom'})});
function initPresentZoom(){
  const layer=$('#pdf-present'),popover=$('#chrome-popover');
  let drag=null;
  layer.addEventListener('click',event=>{
    const control=event.target.closest('[data-present-zoom]')?.dataset.presentZoom;
    if(control==='menu')openPresentZoomMenu(event.target.closest('button'));
    else if(control)setPresentZoom(Math.round(presentPercent()*(control==='in'?1.1:1/1.1)));
    // A drag moved the page: the click that ends it does not turn the page.
    if(control||drag?.moved){event.stopPropagation();}
    drag=null;
  },true);
  layer.addEventListener('pointerdown',event=>{if(layer.classList.contains('zoomed')&&!event.target.closest('.pdf-present-bar'))drag={x:event.clientX,y:event.clientY,left:layer.scrollLeft,top:layer.scrollTop,moved:false};});
  layer.addEventListener('pointermove',event=>{
    if(!drag||!event.buttons)return;
    const dx=event.clientX-drag.x,dy=event.clientY-drag.y;
    if(Math.hypot(dx,dy)>4)drag.moved=true;
    if(drag.moved){layer.scrollLeft=drag.left-dx;layer.scrollTop=drag.top-dy;layer.classList.add('dragging');}
  });
  addEventListener('pointerup',()=>layer.classList.remove('dragging'));
  layer.addEventListener('wheel',event=>{if(event.ctrlKey){event.preventDefault();setPresentZoom(Math.round(presentPercent()*(event.deltaY<0?1.1:1/1.1)));}},{passive:false});
  document.addEventListener('keydown',event=>{
    if(!pdf.present||!(event.ctrlKey||event.metaKey))return;
    const step={'=':1.1,'+':1.1,'-':1/1.1}[event.key];
    if(step){event.preventDefault();setPresentZoom(Math.round(presentPercent()*step));}
    else if(event.key==='0'){event.preventDefault();setPresentZoom('Fit');}
  },true);
  popover.addEventListener('click',event=>{
    const preset=event.target.closest('[data-present-preset]')?.dataset.presentPreset;
    if(preset){setPresentZoom(preset);closeChromePopover();return;}
    if(event.target.id==='present-zoom-reset')setPresentZoom('Fit');
  });
  popover.addEventListener('input',event=>{
    if(event.target.id==='present-zoom')setPresentZoom(Math.round(PRESENT_ZOOM_MIN*Math.pow(PRESENT_ZOOM_MAX/PRESENT_ZOOM_MIN,+event.target.value)));
    if(event.target.id==='present-zoom-input'){const percent=+event.target.value.replace(/\D/g,'');if(percent>=PRESENT_ZOOM_MIN&&percent<=PRESENT_ZOOM_MAX)setPresentZoom(percent);}
  });
  new ResizeObserver(()=>{if(pdf.present)applyPresentZoom();}).observe(layer);
}
initPresentZoom();
