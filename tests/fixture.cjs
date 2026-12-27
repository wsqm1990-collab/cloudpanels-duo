// Run using Node.js 22+ with MEGAjs 1.3.10 installed for this test only.
// The generated test material never leaves this folder, except to run in the local emulator.
const fs=require("fs"),vm=require("vm");
const lib=process.argv[2] || "./node_modules/megajs/dist/main.browser-umd.js";
vm.runInThisContext(fs.readFileSync(lib,"utf8"));
const stream=mega.encrypt();const parts=[];
stream.on('data',chunk=>parts.push(Buffer.from(chunk)));
stream.on('end',()=>{
 fs.writeFileSync("localfixture.dat",Buffer.concat(parts));
 fs.writeFileSync("testfile.local",Buffer.from(stream.key));
});
stream.end(fs.readFileSync("../assets/Lumen.cbz"));
