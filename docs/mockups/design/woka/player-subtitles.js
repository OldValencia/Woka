const subtitleDefaults={size:'Auto',font:'System',color:'White',background:75,outline:'On'};
const subtitleLook={...subtitleDefaults};
const subtitleColors=['White','Yellow','Cyan','Green','Pink','Red'];
const subtitlePicker=document.createElement('input');
subtitlePicker.type='file';
subtitlePicker.hidden=true;
subtitlePicker.accept='.srt,.ass,.ssa,.vtt,.sub,.sup,.idx';
let subtitleCustomize=false;

function subtitleTracks(){
  return playerFixture().subtitles??[];
}

function hasPrototypeSubtitles(){
  return subtitleTracks().length>0||playerChoices().sidecars.length>0;
}

function subtitleIsBitmap(){
  const choice=playerChoices();
  return subtitleTracks().some(track=>track.id===choice.subtitle&&track.bitmap)
    ||choice.sidecars.some(track=>track.id===choice.subtitle&&['sup','idx','sub'].includes(track.format));
}

function togglePrototypeSubtitles(){
  const choice=playerChoices();
  choice.subtitle=choice.subtitle==='off'?(subtitleTracks()[0]??choice.sidecars[0])?.id??'off':'off';
  choice.changed=true;
  syncPlayerMenuIcons();
  refreshPlayerMenu();
}

function subtitleListHtml(){
  const {subtitle,sidecars}=playerChoices();
  const embedded=subtitleTracks().map(track=>playerListRow(track.label,'subtitle',track.id,subtitle===track.id)).join('');
  const external=sidecars.map(track=>`<div class="player-sidecar">
    ${playerListRow(`${track.name} · ${track.format.toUpperCase()}`,'subtitle',track.id,subtitle===track.id)}
    <button data-player="removeSubtitle" data-value="${escapeHtml(track.id)}" aria-label="Hide ${escapeHtml(track.name)}">${icon('close')}</button>
  </div>`).join('');
  return `<div class="player-track-list">${playerListRow('Off','subtitle','off',subtitle==='off')}${embedded}${external}</div>
    <hr><button class="player-menu-action" data-player="addSubtitle">Add subtitle file…</button>
    <button class="player-menu-action" data-player="customizeSubtitles" ${subtitleIsBitmap()?'disabled data-tip="PGS / VobSub subtitles are ready-made images."':''}>Customize Subtitles</button>`;
}

function subtitleCustomizeHtml(){
  const pills=(field,options)=>`<div class="player-pills">${options.map(value=>`<button data-player="${field}" data-value="${value}" aria-pressed="${subtitleLook[field]===value}">${value}</button>`).join('')}</div>`;
  return `<div class="player-subtitle-customize">
    ${playerMenuHeader('Subtitle appearance','backSubtitles')}
    <div>${playerHeading('Size')}${pills('size',['Auto','S','M','L','XL'])}</div>
    <div>${playerHeading('Font')}${pills('font',['System','Serif','Mono'])}</div>
    <div>${playerHeading('Color')}<div class="player-swatches">${subtitleColors.map(color=>`<button data-player="color" data-value="${color}" aria-label="${color}" aria-pressed="${subtitleLook.color===color}"></button>`).join('')}</div></div>
    <div>${playerHeading('Background')}${playerStepper('Background','background',`${subtitleLook.background}%`,10)}</div>
    <div>${playerHeading('Outline')}${pills('outline',['On','Off'])}</div>
    <button class="player-menu-action" data-player="resetSubtitleLook">Reset to defaults</button>
  </div>`;
}

function subtitleMenuAction(action,value){
  const choice=playerChoices();
  if(action==='subtitle'){
    choice.subtitle=value;
    choice.changed=true;
  }else if(action==='addSubtitle'){
    subtitlePicker.click();
    return;
  }else if(action==='removeSubtitle'){
    choice.sidecars=choice.sidecars.filter(track=>track.id!==value);
    if(choice.subtitle===value)choice.subtitle='off';
    choice.changed=true;
  }else if(action==='customizeSubtitles'||action==='backSubtitles'){
    subtitleCustomize=action==='customizeSubtitles';
  }else if(action==='resetSubtitleLook'){
    Object.assign(subtitleLook,subtitleDefaults);
  }else if(action==='background'){
    subtitleLook.background=clamp(subtitleLook.background+Number(value),0,100);
  }else if(Object.hasOwn(subtitleLook,action)){
    subtitleLook[action]=value;
  }
  syncPlayerMenuIcons();
  refreshPlayerMenu();
  if(action==='customizeSubtitles'||action==='backSubtitles'){
    const next=subtitleCustomize?'backSubtitles':'customizeSubtitles';
    $('#chrome-popover').querySelector(`[data-player="${next}"]`)?.focus({preventScroll:true});
  }
}

subtitlePicker.addEventListener('change',()=>{
  const file=subtitlePicker.files[0];
  if(!file)return;
  const choice=playerChoices(),format=file.name.split('.').at(-1).toLowerCase();
  const id=`external:${file.name}`;
  if(!choice.sidecars.some(track=>track.id===id))choice.sidecars.push({id,name:file.name,format});
  choice.subtitle=id;
  choice.changed=true;
  subtitlePicker.value='';
  syncPlayerMenuIcons();
  refreshPlayerMenu();
});
