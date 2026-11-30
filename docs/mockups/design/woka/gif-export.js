const GIF_LIMIT_MS=30_000;
const GIF_SCENE_IMAGE='../../assets/screenshots/photo-viewer.png';
const gifTime=ms=>{
  const seconds=Math.floor(ms/1000);
  return `${String(Math.floor(seconds/60)).padStart(2,'0')}:${String(seconds%60).padStart(2,'0')}.${String(ms%1000).padStart(3,'0')}`;
};
function gifTimeMs(text){
  const match=text.trim().match(/^(?:(\d+):)?(\d+)(?:\.(\d{1,3}))?$/);
  if(!match||match[1]&&Number(match[2])>=60)return NaN;
  return Number(match[1]||0)*60000+Number(match[2])*1000+Number((match[3]||'').padEnd(3,'0'));
}
function gifFields(width,height,stem){
  return `<section class="gif-settings" aria-label="GIF settings">
    <div class="gif-setting-group">
      <div class="gif-section-label">Dimensions</div>
      <div class="segmented gif-presets" aria-label="Size preset">
        <button type="button" data-gif-size="fit" aria-pressed="true">Fit to 640 px</button>
        <button type="button" data-gif-size="original" aria-pressed="false">Original</button>
      </div>
      <div class="gif-pair"><label>Width (px)<input class="text-input" id="gif-width" type="number" step="2" min="2" value="${width}"></label>
      <label>Height (px)<input class="text-input" id="gif-height" type="number" step="2" min="2" value="${height}"></label></div>
      <label class="gif-check"><input type="checkbox" id="gif-proportions" checked>Keep proportions</label>
      <div class="gif-error" id="gif-size-error" role="alert" hidden>Use even dimensions up to 4096 × 2304 px, in either orientation.</div>
    </div>
    <div class="gif-setting-group">
      <div class="gif-pair"><label>Frame rate<select id="gif-fps"><option>10 fps</option><option>12.5 fps</option><option>15 fps</option><option selected>20 fps</option><option>25 fps</option></select></label>
      <label>Colour quality<select id="gif-quality"><option value="256">High (256)</option><option value="128">Balanced (128)</option><option value="64">Small (64)</option></select></label></div>
      <details class="gif-advanced"><summary>Advanced</summary>
        <div class="gif-pair"><label>Dithering<select id="gif-dither"><option value="diffusion">Error diffusion</option><option value="ordered">Ordered</option><option value="none">None</option></select></label>
        <label>Loop<select id="gif-loop"><option value="forever">Forever</option><option value="once">Play once</option></select></label></div>
      </details>
      <label class="gif-optimize">
        <span><strong>Optimize GIF</strong><small>Compress unchanged areas without dropping frames.</small></span>
        <input type="checkbox" id="gif-optimize" role="switch" checked>
      </label>
    </div>
    <div class="gif-setting-group">
      <label for="gif-name">File name</label>
      <div class="gif-name-field"><input class="text-input" id="gif-name" type="text" spellcheck="false" value="${escapeHtml(stem)}"><span>.gif</span></div>
      <small id="gif-destination"></small>
    </div>
  </section>`;
}
function gifExportDialog(){
  const media=currentMedia(),total=Math.round(duration()*1000);
  if(state.mode!=='video'||!media.video||total<1)return;
  const frame=cropPixelSize(media.dimensions);
  if(state.rotation%180)frame.reverse();
  const even=px=>Math.max(2,Math.floor(px/2)*2);
  const original=frame.map(even);
  const fit=frame.map(px=>even(px*Math.min(1,640/Math.max(...frame))));
  const length=Math.min(total,GIF_LIMIT_MS);
  const start=clamp(Math.round(state.time*1000),0,total-length);
  const dialog=$('#dialog'),stem=media.name.replace(/\.[^.]+$/,'')+' edited';
  modal('Export GIF',`<div id="gif-export">
    <div class="gif-export-body">
      <section class="gif-selection" aria-label="Preview and range">
        <div class="gif-preview">
          <div class="gif-picture"><div class="gif-scene"><img alt="" src="${GIF_SCENE_IMAGE}" draggable="false"></div><span class="gif-caption" hidden></span></div>
        </div>
        <div class="gif-preview-bar">
          <button type="button" class="quiet gif-play" id="gif-play" aria-label="Play range preview"></button>
          <span id="gif-preview-kind">Range preview</span>
          <output id="gif-time"></output>
        </div>
        <div class="gif-range">
          <div class="gif-range-heading"><div class="gif-section-label">Export range</div>
          <button type="button" id="gif-zoom" class="quiet">Show full timeline</button></div>
          <div id="gif-overview" class="gif-overview" role="slider" tabindex="0" aria-label="Move selection">
            <div class="gif-overview-clips" aria-hidden="true"></div><div class="gif-overview-selection" aria-hidden="true"></div>
          </div>
          <div class="gif-axis"><span>00:00</span><span>${shortTime(total/1000)}</span></div>
          <div id="gif-strip" class="gif-strip" aria-label="Filmstrip">
            <div class="gif-thumbnails" aria-hidden="true"></div>
            <div class="gif-shade gif-shade-start"></div><div class="gif-shade gif-shade-end"></div>
            <div class="gif-selected-window"></div><div class="gif-playhead" aria-hidden="true"></div>
            <button type="button" class="gif-handle" data-edge="start" role="slider" aria-label="Start time"></button>
            <button type="button" class="gif-handle" data-edge="end" role="slider" aria-label="End time"></button>
          </div>
          <div class="gif-range-fields">
            <label>Start<input class="text-input" id="gif-start" type="text" value="${gifTime(start)}"></label>
            <label>End<input class="text-input" id="gif-end" type="text" value="${gifTime(start+length)}"></label>
            <output id="gif-range-length" aria-label="Selected duration"></output>
          </div>
          <div class="gif-error" id="gif-range-error" role="alert" hidden></div>
        </div>
      </section>
      ${gifFields(...fit,stem)}
    </div>
    <div class="gif-footer">
      <div class="gif-file-size"><strong id="gif-size" role="status">Size unavailable</strong><small>GIF has no audio and can be larger than a muted video.</small></div>
      <div class="gif-actions">
        <button type="button" class="quiet" id="gif-cancel">Cancel</button>
        <button type="button" class="secondary" id="gif-generate">Generate preview</button>
        <button type="button" class="primary" id="gif-save">Save GIF</button>
      </div>
    </div>
  </div>`,'gif-export-dialog');
  const root=$('#gif-export');
  const find=selector=>root.querySelector(selector);
  const ui=Object.fromEntries(['width','height','proportions','size-error','fps','quality','dither','loop','optimize','name','destination',
    'play','preview-kind','time','overview','strip','zoom','start','end','range-length','range-error','size','cancel','generate','save']
    .map(id=>[id,find('#gif-'+id)]));
  const handles=[...root.querySelectorAll('.gif-handle')];
  const presets=[...root.querySelectorAll('[data-gif-size]')];
  const picture=find('.gif-picture'),scene=picture.querySelector('.gif-scene'),caption=picture.querySelector('.gif-caption');
  const strip=ui.strip,overview=ui.overview;
  const edits=structuredClone(state);
  const selection={start,end:start+length,time:start};
  let view,drag,fullTimeline=false,selectedSize='fit',lastSizeEdit=0,rangeValid=true,filename='',dimensionsOK=true;
  let preview=false,stale=false,animation=0,playingGif=false,last=0,cursor=start,busy='',job=0;

  const selectedLength=()=>selection.end-selection.start;
  const framesPerSecond=()=>parseFloat(ui.fps.value);
  const sizeValues=()=>[ui.width.valueAsNumber,ui.height.valueAsNumber];
  const rangeWidth=(from,to,base,span)=>[(from-base)/span*100,(to-from)/span*100];
  function recenter(){
    const zoomedSpan=Math.min(total,Math.max(6000,Math.round(selectedLength()*1.3)));
    const span=fullTimeline?total:zoomedSpan;
    view={start:clamp(Math.round(selection.start+(selectedLength()-span)/2),0,total-span),span};
    ui.zoom.hidden=zoomedSpan===total;
    ui.zoom.textContent=fullTimeline?'Zoom to selection':'Show full timeline';
    renderThumbnails();
  }
  function clipAtMs(ms){
    let at=0;
    for(const [index,clip] of edits.clips.entries()){
      const span=Math.round(clip.duration*1000);
      if(ms<at+span||index===edits.clips.length-1){
        const offset=clip.freeze?0:Math.max(0,ms-at)*(clip.speed||1);
        return {index,clip,source:(clip.sourceStart||0)*1000+offset};
      }
      at+=span;
    }
  }
  function appearance(ms){
    const {index,clip,source}=clipAtMs(ms);
    const look={...edits.settings,...clip.settings};
    const phase=source/7500;
    const lookFilter=LOOKS.find(([key])=>key===look.style)?.[2]||'';
    const filter=`brightness(${1+(look.exposure||0)/200}) contrast(${1+(look.contrast||0)/150}) saturate(${1+(look.saturation||0)/100}) hue-rotate(${index*6}deg) ${lookFilter}`;
    return {x:Math.sin(phase)*4,y:Math.cos(phase*.8)*3,filter};
  }
  function renderThumbnails(){
    const count=8;
    const cells=Array.from({length:count},(_,index)=>{
      const frame=appearance(view.start+(index+.5)/count*view.span);
      return `<span style="background-position:${50+frame.x*5}% ${50+frame.y*5}%;filter:${frame.filter}"></span>`;
    }).join('');
    let boundary=0;
    const markers=edits.clips.map(clip=>{
      const position=(boundary-view.start)/view.span*100;
      boundary+=Math.round(clip.duration*1000);
      if(position<0||position>=100||position===0&&!clip.freeze)return '';
      return `<i class="gif-cut-marker${clip.freeze?' freeze':''}" style="left:${position}%"></i>`;
    }).join('');
    find('.gif-thumbnails').innerHTML=cells+markers;
  }
  function positionBand(node,left,width){
    node.style.left=`${left}%`;
    node.style.width=`${width}%`;
  }
  function renderFrame(){
    const frame=appearance(Math.min(total-1,selection.time));
    scene.style.transform=`translate(${frame.x}%,${frame.y}%) scale(1.19) rotate(${edits.rotation}deg) scaleX(${edits.flipped?-1:1}) scaleY(${edits.flippedV?-1:1})`;
    scene.style.filter=frame.filter;
    const text=edits.settings.caption||'';
    const begins=(edits.settings.captionStart??3)*1000;
    const ends=begins+(edits.settings.captionDuration??6)*1000;
    caption.hidden=!edits.captionVisible||!text||selection.time<begins||selection.time>=ends;
    caption.textContent=text;
    ui.time.value=gifTime(selection.time);
    find('.gif-playhead').style.left=`${clamp((selection.time-view.start)/view.span*100,0,100)}%`;
  }
  function renderRange(){
    const [left,width]=rangeWidth(selection.start,selection.end,view.start,view.span);
    positionBand(find('.gif-selected-window'),left,width);
    positionBand(find('.gif-shade-start'),0,Math.max(0,left));
    positionBand(find('.gif-shade-end'),left+width,Math.max(0,100-left-width));
    positionBand(find('.gif-overview-selection'),...rangeWidth(selection.start,selection.end,0,total));
    handles.forEach(handle=>{
      const edge=handle.dataset.edge;
      const min=edge==='start'?Math.max(0,selection.end-GIF_LIMIT_MS):selection.start+1;
      const max=edge==='start'?selection.end-1:Math.min(total,selection.start+GIF_LIMIT_MS);
      handle.style.left=`${edge==='start'?left:left+width}%`;
      sliderValues(handle,min,max,selection[edge],gifTime(selection[edge]));
    });
    sliderValues(overview,0,total-selectedLength(),selection.start,`${gifTime(selection.start)} to ${gifTime(selection.end)}`);
    ui['range-length'].value=`${(selectedLength()/1000).toFixed(selectedLength()%100===0?1:3)} s / 30 s`;
    renderFrame();
  }
  function sliderValues(node,min,max,value,label){
    node.setAttribute('aria-valuemin',min);
    node.setAttribute('aria-valuemax',max);
    node.setAttribute('aria-valuenow',value);
    node.setAttribute('aria-valuetext',label);
  }
  function updateTransport(){
    ui.play.innerHTML=icon(playingGif?'pause':'play');
    ui.play.setAttribute('aria-label',playingGif?'Pause preview':preview?'Play GIF preview':'Play range preview');
    ui['preview-kind'].textContent=preview?'GIF preview · demo':'Range preview';
  }
  function stopPlayback(){
    cancelAnimationFrame(animation);
    animation=0;
    last=0;
    playingGif=false;
    updateTransport();
  }
  function tick(now){
    if(!last)last=now;
    cursor+=now-last;
    last=now;
    if(cursor>=selection.end){
      if(preview&&ui.loop.value==='once'){
        selection.time=selection.end-1;
        renderFrame();
        stopPlayback();
        return;
      }
      cursor=selection.start+(cursor-selection.start)%selectedLength();
    }
    const step=preview?1000/framesPerSecond():1000/30;
    const time=Math.floor(selection.start+Math.floor((cursor-selection.start)/step)*step);
    if(time!==selection.time){
      selection.time=time;
      renderFrame();
    }
    animation=requestAnimationFrame(tick);
  }
  function play(){
    if(playingGif){stopPlayback();return;}
    cursor=selection.time<selection.start||selection.time>=selection.end-1?selection.start:selection.time;
    playingGif=true;
    updateTransport();
    animation=requestAnimationFrame(tick);
  }
  function estimateSize(){
    const [w,h]=sizeValues();
    const count=Math.ceil(selectedLength()/1000*framesPerSecond());
    const colour=Math.log2(Number(ui.quality.value))/8;
    const dither={diffusion:1,ordered:.87,none:.75}[ui.dither.value];
    const packing=ui.optimize.checked?.73:1;
    const bytes=1024+Math.round(w*h*count*.38*colour*dither*packing);
    const unit=bytes>=1e6?'MB':'KB';
    return `Est. ${(bytes/(unit==='MB'?1e6:1e3)).toFixed(1)} ${unit}`;
  }
  function updateActions(){
    ui.generate.disabled=!rangeValid||!dimensionsOK||Boolean(busy);
    ui.save.disabled=ui.generate.disabled||!filename;
    ui.play.disabled=!rangeValid||Boolean(busy);
    ui.generate.textContent=busy==='preview'?'Generating…':preview?'Regenerate preview':'Generate preview';
    ui.save.textContent=busy==='save'?'Exporting…':'Save GIF';
    ui.cancel.textContent=busy?'Cancel export':'Cancel';
    ui.size.textContent=busy?'Measuring…':preview?estimateSize():stale?'Size needs a new preview':'Generate preview to see size';
    if(preview)ui.size.title='Simulated file size for this prototype';
    else ui.size.removeAttribute('title');
  }
  function cancelJob(){
    clearTimeout(job);
    busy='';
  }
  function invalidate(){
    stale=stale||preview;
    preview=false;
    cancelJob();
    stopPlayback();
    updateActions();
  }
  function readRange(){
    const from=gifTimeMs(ui.start.value),to=gifTimeMs(ui.end.value);
    const problem=!Number.isFinite(from)||!Number.isFinite(to)?'Use a timecode such as 00:02.500.'
      :from<0||to>total||to<=from?'Choose a start and end within the video.'
      :to-from>GIF_LIMIT_MS?'Select 30 seconds or less.':'';
    rangeValid=!problem;
    ui['range-error'].textContent=problem;
    ui['range-error'].hidden=rangeValid;
    if(rangeValid){
      selection.start=from;
      selection.end=to;
      selection.time=from;
      recenter();
      renderRange();
    }
    invalidate();
  }
  function setRange(from,to,time=from){
    Object.assign(selection,{start:from,end:to,time});
    ui.start.value=gifTime(from);
    ui.end.value=gifTime(to);
    rangeValid=true;
    ui['range-error'].hidden=true;
    invalidate();
    renderRange();
  }
  function edgeTo(edge,ms){
    if(edge==='start'){
      const from=clamp(ms,Math.max(0,selection.end-GIF_LIMIT_MS),selection.end-1);
      setRange(from,selection.end);
    }else{
      const to=clamp(ms,selection.start+1,Math.min(total,selection.start+GIF_LIMIT_MS));
      setRange(selection.start,to,to-1);
    }
  }
  function shiftRange(from){
    const span=selectedLength();
    from=clamp(from,0,total-span);
    setRange(from,from+span);
    recenter();
    renderRange();
  }
  function atPointer(event,node,span,base=0){
    const bounds=node.getBoundingClientRect();
    return Math.round(base+clamp((event.clientX-bounds.left)/bounds.width,0,1)*span);
  }
  function scrub(ms){
    stopPlayback();
    const step=1000/framesPerSecond();
    selection.time=preview
      ?Math.floor(selection.start+Math.floor((clamp(ms,selection.start,selection.end-1)-selection.start)/step)*step)
      :clamp(ms,0,total-1);
    renderFrame();
  }
  strip.onpointerdown=event=>{
    if(event.button!==0)return;
    const edge=event.target.closest('.gif-handle')?.dataset.edge;
    strip.setPointerCapture(event.pointerId);
    drag={edge,pointer:event.pointerId};
    if(!edge)scrub(atPointer(event,strip,view.span,view.start));
  };
  strip.onpointermove=event=>{
    if(drag?.pointer!==event.pointerId)return;
    const at=atPointer(event,strip,view.span,view.start);
    if(drag.edge)edgeTo(drag.edge,at);
    else scrub(at);
  };
  strip.onlostpointercapture=()=>{
    if(drag?.edge){recenter();renderRange();}
    drag=null;
  };
  let moveOffset=null;
  overview.onpointerdown=event=>{
    if(event.button!==0)return;
    const at=atPointer(event,overview,total);
    moveOffset=at>=selection.start&&at<=selection.end?at-selection.start:Math.round(selectedLength()/2);
    overview.setPointerCapture(event.pointerId);
    shiftRange(at-moveOffset);
  };
  overview.onpointermove=event=>{if(moveOffset!==null)shiftRange(atPointer(event,overview,total)-moveOffset);};
  overview.onlostpointercapture=()=>{moveOffset=null;};
  function keyboardAdjustment(event,move){
    const delta={'ArrowLeft':-1,'ArrowDown':-1,'ArrowRight':1,'ArrowUp':1}[event.key];
    if(!delta)return;
    event.preventDefault();
    move(delta*(event.shiftKey?1000:100));
  }
  handles.forEach(handle=>handle.onkeydown=event=>keyboardAdjustment(event,delta=>{
    const edge=handle.dataset.edge;
    edgeTo(edge,selection[edge]+delta);
    recenter();
    renderRange();
  }));
  overview.onkeydown=event=>keyboardAdjustment(event,delta=>shiftRange(selection.start+delta));
  [ui.start,ui.end].forEach((field,index)=>{
    field.oninput=readRange;
    field.onblur=()=>{if(rangeValid)field.value=gifTime(index===0?selection.start:selection.end);};
  });
  function validateSize(){
    const [width,height]=sizeValues(),short=Math.min(width,height),long=Math.max(width,height);
    dimensionsOK=[width,height].every(side=>Number.isInteger(side)&&side>=2&&side%2===0)&&short<=2304&&long<=4096;
    ui['size-error'].hidden=dimensionsOK;
    picture.style.setProperty('--gif-aspect',dimensionsOK?width/height:frame[0]/frame[1]);
    presets.forEach(button=>{
      const active=button.dataset.gifSize===selectedSize;
      button.setAttribute('aria-pressed',active);
      button.classList.toggle('selected',active);
    });
    invalidate();
  }
  function linkSize(){
    const value=sizeValues()[lastSizeEdit];
    if(!ui.proportions.checked||!Number.isInteger(value)||value<2)return;
    const other=1-lastSizeEdit;
    [ui.width,ui.height][other].value=Math.max(2,2*Math.round(value*frame[other]/frame[lastSizeEdit]/2));
  }
  presets.forEach(button=>button.onclick=()=>{
    selectedSize=button.dataset.gifSize;
    [ui.width.value,ui.height.value]=selectedSize==='fit'?fit:original;
    validateSize();
  });
  [ui.width,ui.height].forEach((field,index)=>field.oninput=()=>{
    selectedSize='custom';
    lastSizeEdit=index;
    linkSize();
    validateSize();
  });
  ui.proportions.onchange=()=>{if(selectedSize==='custom'){linkSize();validateSize();}};
  [ui.fps,ui.quality,ui.dither,ui.loop,ui.optimize].forEach(field=>field.onchange=invalidate);
  ui.name.oninput=()=>{
    const name=ui.name.value.trim().replace(/(?:\.gif)+$/i,'');
    const invalid=!name||/[\\/:*?"<>|]/.test(name)||/[. ]$/.test(name)||name.length>251||
      /^(con|prn|aux|nul|com[1-9]|lpt[1-9])(?:\.|$)/i.test(name);
    filename=invalid?'':name+'.gif';
    ui.name.setAttribute('aria-invalid',invalid);
    ui.destination.classList.toggle('gif-error',invalid);
    ui.destination.textContent=invalid?'Enter a valid file name.':`Beside the source · ${filename}`;
    updateActions();
  };
  ui.name.onblur=()=>{if(filename)ui.name.value=filename.slice(0,-4);};
  function finishExport(){
    const name=filename;
    dialog.close();
    toast(`Prototype export · ${name}`);
  }
  function generate(kind){
    stopPlayback();
    busy=kind;
    updateActions();
    job=setTimeout(()=>{
      if(!dialog.open||!root.isConnected)return;
      cancelJob();
      if(kind==='save'){finishExport();return;}
      preview=true;
      stale=false;
      selection.time=selection.start;
      renderFrame();
      updateActions();
      play();
    },700);
  }
  ui.play.onclick=play;
  ui.zoom.onclick=()=>{
    fullTimeline=!fullTimeline;
    recenter();
    renderRange();
  };
  ui.generate.onclick=()=>generate('preview');
  ui.save.onclick=()=>preview?finishExport():generate('save');
  ui.cancel.onclick=()=>{
    if(!busy){dialog.close();return;}
    cancelJob();
    updateActions();
  };
  dialog.addEventListener('close',function dispose(){
    if(dialog.open&&root.isConnected)return;
    stopPlayback();
    cancelJob();
    dialog.removeEventListener('close',dispose);
  });
  let overviewStart=0;
  find('.gif-overview-clips').innerHTML=edits.clips.map(clip=>{
    const span=Math.round(clip.duration*1000);
    const [left,width]=rangeWidth(overviewStart,overviewStart+span,0,total);
    overviewStart+=span;
    return `<span style="left:${left}%;width:calc(${width}% - 1px)"></span>`;
  }).join('');
  recenter();
  validateSize();
  ui.name.oninput();
  renderRange();
  ui.play.focus({preventScroll:true});
}
