const o={};for(const k of ['ADMIN_PASSWORD','PLAY_SA','TURN_KEY_ID','TURN_KEY_TOKEN'])if(process.env[k])o[k]=process.env[k];console.log(JSON.stringify(o));
