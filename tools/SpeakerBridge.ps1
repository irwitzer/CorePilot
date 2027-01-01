# Windows PowerShell 5.1. Foreground-only developer bridge. No service or listener.
param(
    [string]$Serial,
    [ValidateSet('SoundcoreA3118','SoundcoreA31B1')][string]$Model='SoundcoreA3118',
    [ValidateRange(1,65535)][int]$Port=5041,
    [ValidateRange(1,180)][int]$Minutes=30
)
$ErrorActionPreference='Stop'
$adb=Join-Path $PSScriptRoot '../../CodexWork/Lab/Android/sdk/platform-tools/adb.exe'
if(!(Test-Path -LiteralPath $adb)){$adb=(Get-Command adb.exe -CommandType Application).Source}
if(!$Serial) {
    $tablets=@(& $adb -P $Port devices -l | ForEach-Object {
        if($_ -match '^(\S+)\s+device\s+.*model:SM_P619\b'){$Matches[1]}
    })
    if($tablets.Count -ne 1){throw 'Connect exactly one authorized SM-P619 tablet or specify -Serial.'}
    $Serial=$tablets[0]
}
$target=if($Model -eq 'SoundcoreA3118'){'Motion Boom'}else{'Select 4 Go'}
if ($env:COMPUTERNAME -notmatch '^[A-Za-z0-9._-]{1,48}$'){throw 'Invalid computer name'}
Add-Type -AssemblyName System.Runtime.WindowsRuntime
$cls=[Windows.Devices.Enumeration.DeviceInformation,Windows.Devices.Enumeration,ContentType=WindowsRuntime]
$dev=[Windows.Media.Devices.MediaDevice,Windows.Media.Devices,ContentType=WindowsRuntime]
$t=[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager,Windows.Media.Control,ContentType=WindowsRuntime]
$m=[System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq "AsTask" -and $_.GetParameters().Length -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' } | Select-Object -First 1
function Read-Operation($Type,$Operation) {
    $task=$m.MakeGenericMethod($Type).Invoke($null,@($Operation))
    if(!$task.Wait(2000)){throw 'Windows media operation timed out'}
    $task.Result
}
function Test-SpeakerRoute {
    $id=$dev::GetDefaultAudioRenderId([Windows.Media.Devices.AudioDeviceRole,Windows.Media.Devices,ContentType=WindowsRuntime]::Default)
    if(!$id){return $false}
    $name=(Read-Operation $cls ($cls::CreateFromIdAsync($id))).Name
    return ($name -like "*soundcore $target*" -and $name -notmatch 'Hands-Free|AG Audio|Motion Boom Plus')
}
function Get-ReadyPlayer {
    $players=@($mgr.GetSessions() | Where-Object {$_.GetPlaybackInfo().PlaybackStatus.ToString() -in 'Paused','Playing'})
    if($players.Count -ne 1){return}
    $state=$players[0].GetPlaybackInfo()
    if($state.PlaybackStatus.ToString() -eq 'Playing' -or $state.Controls.IsPlayEnabled){$players[0]}
}
function Invoke-Poll([string]$Ack='0',[string]$Ok='false',[string]$Playing='false') {
    $reply=& $adb -P $Port -s $Serial shell am broadcast --receiver-registered-only -a com.oppzippy.openscq30.debug.SPEAKER_POLL -p com.oppzippy.openscq30.debug --es model $Model --es host $env:COMPUTERNAME --es ack $Ack --ez ok $Ok --ez playing $Playing
    if($LASTEXITCODE){throw 'ADB connection ended'}
    if(($reply -join ' ') -match 'data="play-([0-9]{1,16})"'){return $Matches[1]}
}
$mgr=Read-Operation $t ($t::RequestAsync())
$deadline=[DateTime]::UtcNow.AddMinutes($Minutes)
"OwlSwitch | $target | $Minutes min | Ctrl+C to stop"
$lastStatus=''
while([DateTime]::UtcNow -lt $deadline) {
    Start-Sleep -Milliseconds 950
    $player=$null
    if(!(Test-SpeakerRoute)){$status="Bitte $target als Windows-Ausgabe auswaehlen."}
    else {
        $player=Get-ReadyPlayer
        $status=if(!$player){'Genau einen Windows-Player starten und pausieren.'}else{'Player bereit. In OwlSwitch die Box oeffnen.'}
    }
    if($status -ne $lastStatus){$status; $lastStatus=$status}
    if(!$player){continue}
    if($player.GetPlaybackInfo().PlaybackStatus.ToString() -eq 'Playing'){
        $null=Invoke-Poll -Playing 'true'
        continue
    }
    $request=Invoke-Poll
    if(!$request){continue}
    $ok='false'
    $current=Get-ReadyPlayer
    if($current -and $current.GetPlaybackInfo().PlaybackStatus.ToString() -eq 'Paused' -and $current.SourceAppUserModelId -eq $player.SourceAppUserModelId -and (Test-SpeakerRoute)){
        if(Read-Operation ([bool]) ($player.TryPlayAsync())){
            Start-Sleep -Milliseconds 600
            if($player.GetPlaybackInfo().PlaybackStatus.ToString() -eq 'Playing' -and (Test-SpeakerRoute)){$ok='true'}
        }
    }
    "PC playback $ok"
    $null=Invoke-Poll $request $ok $ok
}
