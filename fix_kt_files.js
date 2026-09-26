const fs = require('fs');
const path = require('path');

const walk = (dir) => {
  let results = [];
  const list = fs.readdirSync(dir);
  list.forEach(file => {
    file = path.join(dir, file);
    const stat = fs.statSync(file);
    if (stat && stat.isDirectory()) { 
      results = results.concat(walk(file));
    } else { 
      if (file.endsWith('.kt')) results.push(file);
    }
  });
  return results;
}

const androidSrc = path.join(__dirname, 'apps/android/app/src/main/java');
const files = walk(androidSrc);
let fixedCount = 0;
files.forEach(f => {
  const content = fs.readFileSync(f, 'utf8');
  if (content.endsWith('\\n')) {
    fs.writeFileSync(f, content.slice(0, -2) + '\n', 'utf8');
    console.log('Fixed:', f);
    fixedCount++;
  }
});
console.log(`Fixed ${fixedCount} files.`);
