/* Representative streams for the existing viewer scenes. Menu controls preview local state. */
const playerFixtures={
  video:{
    audio:['English · AAC 5.1','Japanese · AAC Stereo'],
    subtitles:[{id:'english',label:'English · SRT'},{id:'japanese',label:'Japanese · PGS',bitmap:true}],
    chapters:[['By the sea',0],['A sunny afternoon',12],['Evening light',20]]
  },
  audio:{audio:['English · AAC Stereo'],video:['Main angle','Second angle'],interlaced:true},
  track:{audio:['Stereo']}
};
const filePlayerChoices=new Map();
Object.assign(icons,{
  subtitlesOff:'<rect x="3" y="5" width="18" height="14" rx="2.5"/><path d="M7 12h4m3 0h3m-9 3h8M4 3l16 18"/>'
});
const repeatModes=['Off','This file','Folder'];
const hoverMenuSelector='[data-transport="settings"],[data-transport="volume"],[data-transport="subtitles"]';
let playerRepeat=0,playerShuffle=false,playerAmbient=false,playerDeinterlace=true;
let boostVolume=false,volumeBeforeMute=70,playerMenuCloseTimer;
let playerSettingsPage='main';

function playerFixture(){return playerFixtures[currentMedia().id]??{};}
/* R110-004: what the saved document's marks work out to, the unnamed stretch before the first included. */
function playerChapters(){
  const doc=savedSnapshot?JSON.parse(savedSnapshot):state;
  return chapterRanges(doc).map(({chapter,start,end})=>({title:chapter?chapterTitle(chapter):'Untitled',start,end}));
}
function playerChoices(){
  const id=currentMedia().id;
  if(!filePlayerChoices.has(id)){
    filePlayerChoices.set(id,{video:0,audio:0,subtitle:'off',sidecars:[],audioDelay:0,subtitleDelay:0,changed:false});
  }
  return filePlayerChoices.get(id);
}

function playerHeading(label){return `<div class="player-menu-heading">${label}</div>`;}
function playerListRow(label,action,value,selected){
  return `<button class="player-track-row" data-player="${action}" data-value="${escapeHtml(value)}" aria-pressed="${selected}">${escapeHtml(label)}</button>`;
}
function playerValueRow(label,value,action,selected){
  return `<button class="player-value-row" data-player="${action}" aria-pressed="${selected}"><span>${label}</span><b>${value}</b></button>`;
}
function playerStepper(label,action,value,step){
  return `<div class="player-stepper" role="group" aria-label="${label}">
    <button data-player="${action}" data-value="-${step}" aria-label="Decrease ${label}">−</button>
    <b>${value}</b><button data-player="${action}" data-value="${step}" aria-label="Increase ${label}">+</button>
  </div>`;
}
function speedLabel(speed){return `${Math.floor(speed*100)/100}×`;}
function syncDelay(label,action,ms){
  const value=ms<0?`−${Math.abs(ms)} ms`:ms>0?`+${ms} ms`:'0 ms';
  return `<span class="player-field-label">${label}</span>${playerStepper(label,action,value,50)}`;
}

function playerMenuHeader(title,backAction='settingsPage',extra=''){
  return `<div class="player-menu-header"><button class="player-menu-icon" data-player="${backAction}" data-value="main" aria-label="Back">${icon('chevronLeft')}</button>
    <b>${title}</b>${extra}</div>`;
}

function playerSettingsLink(title,page){
  return `<button class="player-settings-link" data-player="settingsPage" data-value="${page}">${title}${icon('chevronRight')}</button>`;
}

function playerQuickSettingsHtml(){
  const {interlaced}=playerFixture();
  const isVideo=transportKind==='video';
  const hasChapters=isVideo&&playerChapters().length>0;
  const links=isVideo?`<hr>
    ${hasChapters?playerSettingsLink('Chapters','chapters'):''}
    ${playerFixture().audio?.length||hasPrototypeSubtitles()?playerSettingsLink('Sync','sync'):''}
    ${playerSettingsLink('Tracks','tracks')}`:'';
  const fullscreen=isVideo&&windowMode==='fullscreen';
  const picture=isVideo&&(interlaced||fullscreen)?`<hr>
    ${interlaced?playerValueRow('Deinterlace',playerDeinterlace?'Auto':'Off','deinterlace',playerDeinterlace):''}
    ${fullscreen?playerValueRow('Ambient fill',playerAmbient?'On':'Off','ambient',playerAmbient):''}`:'';
  return `<div class="player-settings-scroll player-settings-main">
    <label class="player-speed-label" for="player-speed">Speed <b>${speedLabel(viewerSpeed)}</b></label>
    <div class="player-speed-track"><input id="player-speed" type="range" min="0.5" max="2" step="0.01" value="${viewerSpeed}" aria-label="Speed"></div>
    ${playerValueRow('Repeat',repeatModes[playerRepeat],'repeat',playerRepeat!==0)}
    ${playerValueRow('Shuffle',playerShuffle?'On':'Off','shuffle',playerShuffle)}
    ${playerValueRow('Time left',remainingTime?'Remaining':'Total','time',remainingTime)}
    ${links}${picture}</div>`;
}

function playerSettingsHtml(){
  const choice=playerChoices();
  const {video,audio}=playerFixture();
  if(playerSettingsPage==='chapters'){
    const edit=`<button class="player-menu-icon" data-player="editChapters" aria-label="Edit chapters" data-tip="Edit chapters">${icon('markup')}</button>`;
    const rows=playerChapters().map(({title,start,end})=>`<button class="player-track-row player-chapter" data-player="chapter" data-value="${start}" aria-pressed="${state.time>=start&&state.time<end}">
      <span>${escapeHtml(title)}</span><time>${shortTime(start)}</time></button>`).join('');
    return `${playerMenuHeader('Chapters','settingsPage',edit)}<div class="player-track-list">${rows}</div>`;
  }
  if(playerSettingsPage==='sync'){
    return `${playerMenuHeader('Sync')}<div class="player-settings-scroll">
      ${hasPrototypeSubtitles()?syncDelay('Subtitles','subtitleDelay',choice.subtitleDelay):''}
      ${audio?.length?syncDelay('Audio','audioDelay',choice.audioDelay):''}
      <button class="player-menu-action player-reset" data-player="resetSync" ${choice.audioDelay||choice.subtitleDelay?'':'disabled'}>Reset sync</button></div>`;
  }
  if(playerSettingsPage==='tracks'){
    const videoRows=video?.length>1?playerHeading('Video Track')+video.map((track,index)=>playerListRow(track,'video',index,choice.video===index)).join(''):'';
    return `${playerMenuHeader('Tracks')}<div class="player-settings-scroll">${videoRows}
      <button class="player-menu-action player-reset" data-player="resetTracks" ${choice.changed?'':'disabled'}>Reset tracks for this file</button></div>`;
  }
  return playerQuickSettingsHtml();
}

function volumeMenuHtml(){
  const tracks=playerFixture().audio??[],choice=playerChoices();
  const max=boostVolume?300:100;
  const trackList=tracks.length>1?`<div class="player-track-list player-audio-tracks">${tracks.map((track,index)=>playerListRow(track,'audio',index,choice.audio===index)).join('')}</div><div class="player-volume-divider"></div>`:'';
  return `${trackList}<div class="player-volume-column">
    <output id="player-volume-label" for="player-volume">${listenVolume}%</output>
    <div class="player-volume-track" style="--volume-fill:${listenVolume/max*100}%">${boostVolume?'<i aria-hidden="true"><span>100%</span></i>':''}<input id="player-volume" type="range" min="0" max="${max}" value="${listenVolume}" aria-label="Volume"></div>
    <label class="player-boost">Boost<input type="checkbox" id="player-boost" ${boostVolume?'checked':''}></label>
  </div>`;
}

function syncPlayerMenuIcons(){
  const volume=$('#viewer-volume-button'),subs=$('#viewer-subtitles');
  if(volume){
    const iconName=listenVolume?'sound':'mute';
    if(volume.dataset.icon!==iconName){volume.innerHTML=icon(iconName);volume.dataset.icon=iconName;}
    volume.setAttribute('aria-label',listenVolume?'Mute':'Unmute');
  }
  if(subs){
    const off=playerChoices().subtitle==='off';
    const iconName=off?'subtitlesOff':'subtitles';
    if(subs.dataset.icon!==iconName){subs.innerHTML=icon(iconName);subs.dataset.icon=iconName;}
    subs.classList.toggle('subtitles-off',off);
    subs.setAttribute('aria-label',off?'Subtitles: Off':'Subtitles');
  }
}

function setPrototypeVolume(volume){
  listenVolume=clamp(volume,0,boostVolume?300:100);
  const slider=$('#player-volume');
  if(slider){
    slider.value=listenVolume;
    slider.parentElement.style.setProperty('--volume-fill',`${listenVolume/Number(slider.max)*100}%`);
    $('#player-volume-label').textContent=`${listenVolume}%`;
  }
  syncViewerPlayback();
}
function togglePrototypeMute(){
  if(listenVolume){volumeBeforeMute=listenVolume;setPrototypeVolume(0);}
  else setPrototypeVolume(volumeBeforeMute);
}

function refreshPlayerMenu(){
  const popover=$('#chrome-popover'),anchor=popoverAnchor;
  if(!anchor?.matches(hoverMenuSelector)||popover.hidden)return;
  const kind=anchor.dataset.transport;
  const oldScroll=$('.player-settings-scroll')?.scrollTop??0;
  const active=document.activeElement;
  const focused=popover.contains(active)?active.dataset.player:null;
  const focusedValue=active?.dataset.value;
  popover.classList.toggle('subtitle-style-dropup',kind==='subtitles'&&subtitleCustomize);
  popover.innerHTML=kind==='settings'?playerSettingsHtml():kind==='volume'?volumeMenuHtml():subtitleCustomize?subtitleCustomizeHtml():subtitleListHtml();
  if(oldScroll&&$('.player-settings-scroll'))$('.player-settings-scroll').scrollTop=oldScroll;
  if(focused){
    [...popover.querySelectorAll('[data-player]')].find(node=>node.dataset.player===focused&&node.dataset.value===focusedValue)?.focus({preventScroll:true});
  }
  const right=anchor.getBoundingClientRect().right+24;
  const top=$('#viewer-playback').getBoundingClientRect().top-8-popover.offsetHeight;
  popover.style.left=`${clamp(right-popover.offsetWidth,8,innerWidth-popover.offsetWidth-8)}px`;
  popover.style.top=`${Math.max(8,top)}px`;
}

function showPlayerMenu(anchor){
  clearTimeout(playerMenuCloseTimer);
  if(popoverAnchor===anchor&&!$('#chrome-popover').hidden)return;
  closeChromePopover();hideTooltip();
  const kind=anchor.dataset.transport,popover=$('#chrome-popover');
  popoverAnchor=anchor;
  anchor.setAttribute('aria-expanded','true');
  popover.classList.remove('zoom-popover');
  popover.classList.add('transport-dropup');
  popover.classList.toggle('transport-volume',kind==='volume');
  popover.setAttribute('aria-label',{settings:'Settings',volume:'Volume',subtitles:'Subtitles'}[kind]);
  subtitleCustomize=false;
  playerSettingsPage='main';
  popover.hidden=false;
  refreshPlayerMenu();
}
function playerMenuIsPinned(){
  return popoverAnchor?.dataset.transport==='subtitles'&&subtitleCustomize;
}
function dismissPlayerMenuSoon(anchor){
  clearTimeout(playerMenuCloseTimer);
  playerMenuCloseTimer=setTimeout(()=>{if(popoverAnchor===anchor&&!playerMenuIsPinned())closeChromePopover();},300);
}

function playerMenuAction(action,value){
  const choice=playerChoices();
  if(action==='settingsPage'){
    const previous=playerSettingsPage;
    playerSettingsPage=value;
    refreshPlayerMenu();
    const focusValue=value==='main'?previous:'main';
    $('#chrome-popover').querySelector(`[data-player="settingsPage"][data-value="${focusValue}"]`)?.focus({preventScroll:true});
    return;
  }
  if(action==='editChapters'){
    const here=chapterRanges().find(range=>range.chapter&&state.time>=range.start&&state.time<range.end);
    state.selection=here?.chapter.id??null;
    render();
    setViewer(false);
    return;
  }
  const commands={
    repeat:()=>{playerRepeat=(playerRepeat+1)%repeatModes.length;},
    shuffle:()=>{playerShuffle=!playerShuffle;},
    time:()=>{remainingTime=!remainingTime;},
    chapter:()=>{state.time=Number(value);updatePlayhead();},
    ambient:()=>{playerAmbient=!playerAmbient;},
    deinterlace:()=>{playerDeinterlace=!playerDeinterlace;},
    resetSync:()=>{choice.audioDelay=0;choice.subtitleDelay=0;choice.changed=true;},
    resetTracks:()=>{Object.assign(choice,{video:0,audio:0,subtitle:'off',audioDelay:0,subtitleDelay:0,changed:false});},
  };
  if(action==='video'||action==='audio'){
    choice[action]=Number(value);choice.changed=true;
  }else if(action==='audioDelay'||action==='subtitleDelay'){
    choice[action]=clamp(choice[action]+Number(value),-30000,30000);choice.changed=true;
  }else if(commands[action]){
    commands[action]();
  }else{
    subtitleMenuAction(action,value);
    return;
  }
  syncViewerPlayback();
  refreshPlayerMenu();
}

function initPlayerMenus(bar){
  const popover=$('#chrome-popover');
  document.body.append(subtitlePicker);
  const inMenu=node=>node&&popover.contains(node);
  bar.addEventListener('pointerover',event=>{
    if(playerMenuIsPinned())return;
    const anchor=event.target.closest(hoverMenuSelector);
    if(anchor&&!anchor.contains(event.relatedTarget))showPlayerMenu(anchor);
    if(event.target.id==='viewer-seek'&&popoverAnchor?.matches(hoverMenuSelector))closeChromePopover();
  });
  bar.addEventListener('pointerout',event=>{
    const anchor=event.target.closest(hoverMenuSelector);
    if(anchor&&anchor===popoverAnchor&&!anchor.contains(event.relatedTarget)&&!inMenu(event.relatedTarget))dismissPlayerMenuSoon(anchor);
  });
  popover.addEventListener('pointerenter',()=>clearTimeout(playerMenuCloseTimer));
  popover.addEventListener('pointerleave',event=>{
    if(!playerMenuIsPinned()&&popoverAnchor?.matches(hoverMenuSelector)&&!popoverAnchor.contains(event.relatedTarget))dismissPlayerMenuSoon(popoverAnchor);
  });
  popover.addEventListener('click',event=>{
    const control=event.target.closest('[data-player]');
    if(control&&!control.disabled)playerMenuAction(control.dataset.player,control.dataset.value);
  });
  popover.addEventListener('input',event=>{
    const control=event.target;
    if(control.id==='player-volume')setPrototypeVolume(Number(control.value));
    if(control.id==='player-speed'){
      const speed=Number(control.value);
      if(Math.abs(speed-1)<.04)control.value=1;
      $('.player-speed-label b').textContent=speedLabel(Number(control.value));
    }
  });
  popover.addEventListener('change',event=>{
    if(event.target.id==='player-speed')viewerSpeed=Number(event.target.value);
    if(event.target.id==='player-boost'){
      boostVolume=event.target.checked;
      setPrototypeVolume(listenVolume);
      refreshPlayerMenu();
    }
  });
  popover.addEventListener('contextmenu',event=>{
    if(event.target.id==='player-speed'){event.preventDefault();viewerSpeed=1;refreshPlayerMenu();}
    if(event.target.id==='player-volume'){event.preventDefault();setPrototypeVolume(100);}
  });
  const wheel=event=>{
    if(!event.target.closest('.player-volume-column,#viewer-volume-button'))return;
    event.preventDefault();
    setPrototypeVolume(listenVolume+(event.deltaY>0?-5:5));
  };
  bar.addEventListener('wheel',wheel,{passive:false});
  popover.addEventListener('wheel',wheel,{passive:false});
}
