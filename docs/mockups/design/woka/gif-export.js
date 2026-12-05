const GIF_LIMIT_MS=30_000;
const GIF_MIN_VIEW_MS=5_000;
const GIF_SCENE_IMAGE='../../assets/screenshots/photo-viewer.png';
const GIF_SIZES=[320,480,640];
const GIF_RATES=[10,15,20,25];
const GIF_COLOURS=[256,128,64];
const gifTime=(ms,withHours=false)=>{
  const seconds=Math.floor(ms/1000),hours=Math.floor(seconds/3600);
  const minutes=withHours?Math.floor(seconds/60)%60:Math.floor(seconds/60);
  const tail=`${String(minutes).padStart(2,'0')}:${String(seconds%60).padStart(2,'0')}.${String(ms%1000).padStart(3,'0')}`;
  return withHours?`${hours}:${tail}`:tail;
};
function gifTimeMs(text){
  const match=text.trim().match(/^(?:(?:(\d+):)?(\d+):)?(\d+)(?:\.(\d{1,3}))?$/);
  if(!match||match[2]&&Number(match[3])>=60||match[1]&&Number(match[2])>=60)return NaN;
  return Number(match[1]||0)*3600000+Number(match[2]||0)*60000+Number(match[3])*1000+Number((match[4]||'').padEnd(3,'0'));
}
const gifSegments=(name,values,selected,label)=>`<div class="segmented gif-segments" role="radiogroup" aria-label="${label}">${
  values.map(([value,text])=>`<button type="button" data-gif-${name}="${value}" aria-pressed="${value===selected}" class="${value===selected?'selected':''}">${text}</button>`).join('')}</div>`;
function gifFields(sizes,stem){
  return `<section class="gif-settings" aria-label="GIF settings">
    <div class="gif-setting-group">
      <div class="gif-section-label">Size</div>
      ${gifSegments('size',sizes,'480','Size')}
      <div class="gif-custom" id="gif-custom" hidden>
        <div class="gif-pair"><label>Width (px)<input class="text-input" id="gif-width" type="number" step="2" min="2"></label>
        <label>Height (px)<input class="text-input" id="gif-height" type="number" step="2" min="2"></label></div>
        <label class="gif-check"><input type="checkbox" id="gif-proportions" checked>Keep proportions</label>
      </div>
      <small id="gif-pixels"></small>
      <div class="gif-error" id="gif-size-error" role="alert" hidden>Use even dimensions up to 4096 × 2304 px, in either orientation.</div>
    </div>
    <div class="gif-setting-group">
      <div class="gif-section-label">Frame rate</div>
      ${gifSegments('rate',GIF_RATES.map(rate=>[String(rate),`${rate} fps`]),'15','Frame rate')}
      <small>Fewer frames per second: smaller file, choppier motion.</small>
    </div>
    <div class="gif-setting-group">
      <div class="gif-section-label">Colours</div>
      ${gifSegments('colours',GIF_COLOURS.map(count=>[String(count),String(count)]),'256','Colours')}
      <small>Fewer colours: smaller file, visible banding.</small>
    </div>
    <div class="gif-setting-group">
      <label class="gif-loop">
        <span><strong>Loop</strong><small id="gif-loop-note">Plays again from the start.</small></span>
        <input type="checkbox" id="gif-loop" role="switch" checked>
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
  const long=Math.max(...frame);
  const fitTo=side=>frame.map(px=>even(px*Math.min(1,side/long)));
  const sizes=[...GIF_SIZES.filter(side=>side<long).map(side=>[String(side),`${side} px`]),['original','Original'],['custom','Custom']];
  const hours=total>=3600000;
  const stamp=ms=>gifTime(ms,hours);
  const length=Math.min(total,GIF_LIMIT_MS);
  const start=clamp(Math.round(state.time*1000),0,total-length);
  const dialog=$('#dialog'),stem=media.name.replace(/\.[^.]+$/,'')+' edited';
  const folder=media.path?media.path.replace(/[\\/][^\\/]*$/,''):'D:\\Movies';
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
            <div class="gif-zoom" role="group" aria-label="Timeline zoom">
              <button type="button" class="quiet" id="gif-zoom-out" aria-label="Zoom out">${icon('minus')}</button>
              <button type="button" class="quiet" id="gif-zoom-in" aria-label="Zoom in">${icon('plus')}</button>
            </div>
          </div>
          <div id="gif-overview" class="gif-overview" role="slider" tabindex="0" aria-label="Move selection">
            <div class="gif-overview-clips" aria-hidden="true"></div><div class="gif-overview-view" aria-hidden="true"></div><div class="gif-overview-selection" aria-hidden="true"></div>
          </div>
          <div class="gif-axis"><span id="gif-view-start"></span><span id="gif-view-end"></span></div>
          <div id="gif-strip" class="gif-strip" aria-label="Filmstrip. Ctrl and scroll to zoom, Shift and scroll to move along the video.">
            <div class="gif-thumbnails" aria-hidden="true"></div>
            <div class="gif-shade gif-shade-start"></div><div class="gif-shade gif-shade-end"></div>
            <div class="gif-selected-window"></div><div class="gif-playhead" aria-hidden="true"></div>
            <button type="button" class="gif-handle" data-edge="start" role="slider" aria-label="Start time"></button>
            <button type="button" class="gif-handle" data-edge="end" role="slider" aria-label="End time"></button>
          </div>
          <div class="gif-range-fields">
            <label>Start<input class="text-input" id="gif-start" type="text" value="${stamp(start)}"></label>
            <label>End<input class="text-input" id="gif-end" type="text" value="${stamp(start+length)}"></label>
            <output id="gif-range-length" aria-label="Selected duration"></output>
          </div>
          <div class="gif-error" id="gif-range-error" role="alert" hidden></div>
        </div>
      </section>
      ${gifFields(sizes,stem)}
    </div>
    <div class="gif-footer">
      <div class="gif-file-size"><strong id="gif-size" role="status"></strong><small>GIF has no sound and can be larger than the video it comes from.</small></div>
      <div class="gif-actions">
        <button type="button" class="quiet" id="gif-cancel">Cancel</button>
        <button type="button" class="secondary" id="gif-generate">Preview</button>
        <button type="button" class="primary" id="gif-save">Save GIF</button>
      </div>
    </div>
  </div>`,'gif-export-dialog');
  const root=$('#gif-export');
  const find=selector=>root.querySelector(selector);
  const ui=Object.fromEntries(['width','height','proportions','custom','pixels','size-error','loop','loop-note','name','destination',
    'play','preview-kind','time','overview','strip','zoom-in','zoom-out','view-start','view-end','start','end','range-length','range-error',
    'size','cancel','generate','save'].map(id=>[id,find('#gif-'+id)]));
  const handles=[...root.querySelectorAll('.gif-handle')];
  const picture=find('.gif-picture'),scene=picture.querySelector('.gif-scene'),caption=picture.querySelector('.gif-caption');
  const strip=ui.strip,overview=ui.overview;
  const edits=structuredClone(state);
  const selection={start,end:start+length,time:start};
  const choice={size:'480',rate:'15',colours:'256'};
  let view,drag=null,autoScroll=0,lastSizeEdit=0,rangeValid=true,filename='',dimensionsOK=true;
  let preview=false,stale=false,animation=0,playingGif=false,last=0,cursor=start,busy='',job=0,progress=0;

  const selectedLength=()=>selection.end-selection.start;
  const framesPerSecond=()=>Number(choice.rate);
  const sizeValues=()=>[ui.width.valueAsNumber,ui.height.valueAsNumber];
  const rangeWidth=(from,to,base,span)=>[(from-base)/span*100,(to-from)/span*100];
  /* The view always leaves room for the whole 30-second limit, so an edge reaches it in one drag. */
  function fitView(){
    const span=Math.min(total,Math.max(60_000,selectedLength()*2));
    view={start:clamp(Math.round(selection.start+(selectedLength()-span)/2),0,total-span),span};
    renderView();
  }
  function setView(from,span){
    span=clamp(Math.round(span),Math.min(total,GIF_MIN_VIEW_MS),total);
    view={start:clamp(Math.round(from),0,total-span),span};
    renderView();
  }
  function zoomAround(factor,at=selection.start+selectedLength()/2){
    const fraction=(at-view.start)/view.span,span=view.span*factor;
    setView(at-fraction*span,span);
  }
  function revealSelection(){
    if(selection.start<view.start)setView(selection.start,view.span);
    else if(selection.end>view.start+view.span)setView(selection.end-view.span,view.span);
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
  function renderView(){
    const count=10;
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
    positionBand(find('.gif-overview-view'),...rangeWidth(view.start,view.start+view.span,0,total));
    ui['view-start'].textContent=stamp(view.start);
    ui['view-end'].textContent=stamp(view.start+view.span);
    ui['zoom-in'].disabled=view.span<=Math.min(total,GIF_MIN_VIEW_MS);
    ui['zoom-out'].disabled=view.span>=total;
    if(selection)renderRange();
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
    ui.time.value=stamp(selection.time);
    const at=(selection.time-view.start)/view.span*100;
    const playhead=find('.gif-playhead');
    playhead.hidden=at<0||at>100;
    playhead.style.left=`${clamp(at,0,100)}%`;
  }
  function renderRange(){
    const [left,width]=rangeWidth(selection.start,selection.end,view.start,view.span);
    positionBand(find('.gif-selected-window'),left,width);
    positionBand(find('.gif-shade-start'),0,clamp(left,0,100));
    positionBand(find('.gif-shade-end'),clamp(left+width,0,100),clamp(100-left-width,0,100));
    positionBand(find('.gif-overview-selection'),...rangeWidth(selection.start,selection.end,0,total));
    handles.forEach(handle=>{
      const edge=handle.dataset.edge;
      const min=edge==='start'?Math.max(0,selection.end-GIF_LIMIT_MS):selection.start+1;
      const max=edge==='start'?selection.end-1:Math.min(total,selection.start+GIF_LIMIT_MS);
      const at=edge==='start'?left:left+width;
      handle.hidden=at<0||at>100;
      handle.style.left=`${at}%`;
      sliderValues(handle,min,max,selection[edge],stamp(selection[edge]));
    });
    sliderValues(overview,0,total-selectedLength(),selection.start,`${stamp(selection.start)} to ${stamp(selection.end)}`);
    ui['range-length'].value=`${(selectedLength()/1000).toFixed(1)} s of 30 s`;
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
    ui['preview-kind'].textContent=preview?'GIF preview':'Range preview';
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
      if(preview&&!ui.loop.checked){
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
  /* Simulated in the prototype; Woka measures the bytes it has written. */
  function estimatedBytes(){
    const [w,h]=sizeValues();
    const count=Math.ceil(selectedLength()/1000*framesPerSecond());
    const colour=.62+.38*Math.log2(Number(choice.colours))/8;
    return 1024+Math.round(w*h*count*.3*colour);
  }
  const megabytes=bytes=>bytes>=1e6?`${(bytes/1e6).toFixed(1)} MB`:`${Math.max(1,Math.round(bytes/1e3))} KB`;
  function sizeText(){
    if(busy)return `≈ ${megabytes(estimatedBytes())} · ${Math.round(progress*100)} %`;
    if(preview)return megabytes(estimatedBytes());
    return stale?'Preview again to update the size':'Preview to see the file size';
  }
  function updateActions(){
    ui.generate.disabled=!rangeValid||!dimensionsOK||Boolean(busy);
    ui.save.disabled=ui.generate.disabled||!filename;
    ui.play.disabled=!rangeValid||Boolean(busy);
    ui.generate.textContent=busy==='preview'?'Encoding…':'Preview';
    ui.save.textContent=busy==='save'?'Saving…':'Save GIF';
    ui.cancel.textContent=busy?'Stop':'Cancel';
    ui.size.textContent=sizeText();
  }
  function cancelJob(){
    clearInterval(job);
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
    const problem=!Number.isFinite(from)||!Number.isFinite(to)?`Use a time such as ${stamp(2500)}.`
      :from<0||to>total||to<=from?'Choose a start and end within the video.'
      :to-from>GIF_LIMIT_MS?'Select 30 seconds or less.':'';
    rangeValid=!problem;
    ui['range-error'].textContent=problem;
    ui['range-error'].hidden=rangeValid;
    if(rangeValid){
      Object.assign(selection,{start:from,end:to,time:from});
      revealSelection();
      renderRange();
    }
    invalidate();
  }
  function setRange(from,to,time=from){
    Object.assign(selection,{start:from,end:to,time});
    ui.start.value=stamp(from);
    ui.end.value=stamp(to);
    rangeValid=true;
    ui['range-error'].hidden=true;
    invalidate();
    renderRange();
  }
  function edgeTo(edge,ms){
    if(edge==='start'){
      setRange(clamp(ms,Math.max(0,selection.end-GIF_LIMIT_MS),selection.end-1),selection.end);
    }else{
      const to=clamp(ms,selection.start+1,Math.min(total,selection.start+GIF_LIMIT_MS));
      setRange(selection.start,to,to-1);
    }
  }
  function shiftRange(from){
    const span=selectedLength();
    from=clamp(from,0,total-span);
    setRange(from,from+span,clamp(selection.time-selection.start+from,from,from+span-1));
  }
  const pointerFraction=(event,node)=>{
    const bounds=node.getBoundingClientRect();
    return (event.clientX-bounds.left)/bounds.width;
  };
  const viewTime=fraction=>Math.round(view.start+clamp(fraction,0,1)*view.span);
  function scrub(ms){
    stopPlayback();
    const step=1000/framesPerSecond();
    selection.time=preview
      ?Math.floor(selection.start+Math.floor((clamp(ms,selection.start,selection.end-1)-selection.start)/step)*step)
      :clamp(ms,0,total-1);
    renderFrame();
  }
  /* An edge dragged past the strip scrolls the view, faster the further the pointer goes. */
  function followEdge(){
    if(!drag?.edge||drag.fraction>=0&&drag.fraction<=1){autoScroll=0;return;}
    const overshoot=drag.fraction<0?drag.fraction:drag.fraction-1;
    setView(view.start+clamp(overshoot,-1,1)*view.span*.06,view.span);
    edgeTo(drag.edge,viewTime(drag.fraction));
    autoScroll=requestAnimationFrame(followEdge);
  }
  strip.onpointerdown=event=>{
    if(event.button!==0)return;
    const edge=event.target.closest('.gif-handle')?.dataset.edge;
    const at=viewTime(pointerFraction(event,strip));
    const inside=!edge&&at>=selection.start&&at<selection.end;
    strip.setPointerCapture(event.pointerId);
    drag={edge,pointer:event.pointerId,x:event.clientX,offset:at-selection.start,inside,moved:false,fraction:pointerFraction(event,strip)};
    if(!edge&&!inside)scrub(at);
  };
  strip.onpointermove=event=>{
    if(drag?.pointer!==event.pointerId){
      const at=viewTime(pointerFraction(event,strip));
      strip.classList.toggle('over-selection',!event.target.closest('.gif-handle')&&at>=selection.start&&at<selection.end);
      return;
    }
    drag.fraction=pointerFraction(event,strip);
    const at=viewTime(drag.fraction);
    if(drag.edge){
      edgeTo(drag.edge,at);
      if(!autoScroll)followEdge();
    }else if(drag.inside){
      drag.moved=drag.moved||Math.abs(event.clientX-drag.x)>3;
      if(drag.moved){
        strip.classList.add('moving');
        shiftRange(at-drag.offset);
      }
    }else scrub(at);
  };
  strip.onlostpointercapture=()=>{
    if(drag?.inside&&!drag.moved)scrub(selection.start+drag.offset);
    cancelAnimationFrame(autoScroll);
    autoScroll=0;
    strip.classList.remove('moving');
    drag=null;
  };
  /* The editor timeline's wheel (RD-301): Ctrl zooms around the pointer, sideways or Shift pans. */
  strip.onwheel=event=>{
    const sideways=Math.abs(event.deltaX)>Math.abs(event.deltaY)?event.deltaX:event.shiftKey?event.deltaY:0;
    if(event.ctrlKey||event.metaKey){
      event.preventDefault();
      zoomAround(event.deltaY>0?1.25:.8,viewTime(pointerFraction(event,strip)));
    }else if(sideways){
      event.preventDefault();
      setView(view.start+sideways/strip.clientWidth*view.span,view.span);
    }
  };
  let moveOffset=null;
  overview.onpointerdown=event=>{
    if(event.button!==0)return;
    const at=Math.round(clamp(pointerFraction(event,overview),0,1)*total);
    moveOffset=at>=selection.start&&at<=selection.end?at-selection.start:Math.round(selectedLength()/2);
    overview.setPointerCapture(event.pointerId);
    shiftRange(at-moveOffset);
    revealSelection();
  };
  overview.onpointermove=event=>{
    if(moveOffset===null)return;
    shiftRange(Math.round(clamp(pointerFraction(event,overview),0,1)*total)-moveOffset);
    revealSelection();
  };
  overview.onlostpointercapture=()=>{moveOffset=null;};
  ui['zoom-in'].onclick=()=>zoomAround(.625);
  ui['zoom-out'].onclick=()=>zoomAround(1.6);
  function keyboardAdjustment(event,move){
    const delta={'ArrowLeft':-1,'ArrowDown':-1,'ArrowRight':1,'ArrowUp':1}[event.key];
    if(!delta)return;
    event.preventDefault();
    move(delta*(event.shiftKey?1000:100));
  }
  handles.forEach(handle=>handle.onkeydown=event=>keyboardAdjustment(event,delta=>{
    const edge=handle.dataset.edge;
    edgeTo(edge,selection[edge]+delta);
    revealSelection();
  }));
  overview.onkeydown=event=>keyboardAdjustment(event,delta=>{
    shiftRange(selection.start+delta);
    revealSelection();
  });
  [ui.start,ui.end].forEach((field,index)=>{
    field.oninput=readRange;
    field.onblur=()=>{if(rangeValid)field.value=stamp(index===0?selection.start:selection.end);};
  });
  function pick(name,value){
    choice[name]=value;
    root.querySelectorAll(`[data-gif-${name}]`).forEach(button=>{
      const active=button.dataset[`gif${name[0].toUpperCase()}${name.slice(1)}`]===value;
      button.setAttribute('aria-pressed',active);
      button.classList.toggle('selected',active);
    });
  }
  function validateSize(){
    const [width,height]=sizeValues(),short=Math.min(width,height),longSide=Math.max(width,height);
    dimensionsOK=[width,height].every(side=>Number.isInteger(side)&&side>=2&&side%2===0)&&short<=2304&&longSide<=4096;
    ui['size-error'].hidden=dimensionsOK;
    ui.pixels.textContent=dimensionsOK?`${width} × ${height} px`:'';
    picture.style.setProperty('--gif-aspect',dimensionsOK?width/height:frame[0]/frame[1]);
    invalidate();
  }
  function linkSize(){
    const value=sizeValues()[lastSizeEdit];
    if(!ui.proportions.checked||!Number.isInteger(value)||value<2)return;
    const other=1-lastSizeEdit;
    [ui.width,ui.height][other].value=Math.max(2,2*Math.round(value*frame[other]/frame[lastSizeEdit]/2));
  }
  function pickSize(value){
    pick('size',value);
    ui.custom.hidden=value!=='custom';
    if(value!=='custom')[ui.width.value,ui.height.value]=value==='original'?frame.map(even):fitTo(Number(value));
    validateSize();
  }
  root.querySelectorAll('[data-gif-size]').forEach(button=>button.onclick=()=>pickSize(button.dataset.gifSize));
  root.querySelectorAll('[data-gif-rate]').forEach(button=>button.onclick=()=>{pick('rate',button.dataset.gifRate);invalidate();});
  root.querySelectorAll('[data-gif-colours]').forEach(button=>button.onclick=()=>{pick('colours',button.dataset.gifColours);invalidate();});
  [ui.width,ui.height].forEach((field,index)=>field.oninput=()=>{
    lastSizeEdit=index;
    linkSize();
    validateSize();
  });
  ui.proportions.onchange=()=>{linkSize();validateSize();};
  ui.loop.onchange=()=>{
    ui['loop-note'].textContent=ui.loop.checked?'Plays again from the start.':'Plays once and stops on the last frame.';
    invalidate();
  };
  ui.name.oninput=()=>{
    const name=ui.name.value.trim().replace(/(?:\.gif)+$/i,'');
    const invalid=!name||/[\\/:*?"<>|]/.test(name)||/[. ]$/.test(name)||name.length>251||
      /^(con|prn|aux|nul|com[1-9]|lpt[1-9])(?:\.|$)/i.test(name);
    filename=invalid?'':name+'.gif';
    ui.name.setAttribute('aria-invalid',invalid);
    ui.destination.classList.toggle('gif-error',invalid);
    ui.destination.textContent=invalid?'Enter a valid file name.':`Saves to ${folder}\\${filename}`;
    updateActions();
  };
  ui.name.onblur=()=>{if(filename)ui.name.value=filename.slice(0,-4);};
  function finishExport(){
    const name=filename;
    dialog.close();
    toast(`Saved ${name} next to the original.`);
  }
  function generate(kind){
    stopPlayback();
    busy=kind;
    progress=0;
    updateActions();
    job=setInterval(()=>{
      if(!dialog.open||!root.isConnected){cancelJob();return;}
      progress=Math.min(1,progress+.08);
      updateActions();
      if(progress<1)return;
      cancelJob();
      if(kind==='save'){finishExport();return;}
      preview=true;
      stale=false;
      selection.time=selection.start;
      renderFrame();
      updateActions();
      play();
    },90);
  }
  ui.play.onclick=play;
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
    cancelAnimationFrame(autoScroll);
    dialog.removeEventListener('close',dispose);
  });
  let overviewStart=0;
  find('.gif-overview-clips').innerHTML=edits.clips.map(clip=>{
    const span=Math.round(clip.duration*1000);
    const [left,width]=rangeWidth(overviewStart,overviewStart+span,0,total);
    overviewStart+=span;
    return `<span style="left:${left}%;width:calc(${width}% - 1px)"></span>`;
  }).join('');
  fitView();
  pickSize(long>480?'480':'original');
  ui.name.oninput();
  renderRange();
  ui.play.focus({preventScroll:true});
}
