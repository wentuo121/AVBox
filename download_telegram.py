from playwright.sync_api import sync_playwright
import time
import os

download_dir = "/workspace/telegram_downloads"
os.makedirs(download_dir, exist_ok=True)

with sync_playwright() as p:
    browser = p.chromium.launch(headless=True)
    context = browser.new_context(accept_downloads=True)
    
    # Set download directory
    page = context.new_page()
    
    # Try APKPure - version history page
    print("Opening APKPure Telegram versions page...")
    try:
        page.goto("https://apkpure.net/cn/telegram/org.telegram.messenger/versions", timeout=30000, wait_until="networkidle")
        print(f"Page title: {page.title()}")
        page.screenshot(path="/workspace/apkpure_versions.png", full_page=True)
        print("Screenshot saved")
        
        # Look for old version entries
        content = page.content()
        print(f"Page content length: {len(content)}")
        
        # Try to find version 10.8 or 10.9
        versions = page.locator("text=/10\\.[89]|11\\.[0-2]/").all()
        print(f"Found {len(versions)} matching version elements")
        
        for i, v in enumerate(versions[:5]):
            try:
                text = v.inner_text()
                print(f"  [{i}] {text}")
            except:
                pass
                
    except Exception as e:
        print(f"APKPure failed: {e}")
    
    # Try alternative source
    print("\nTrying alternative source...")
    try:
        page.goto("https://www.pchome.net/games/641808.html", timeout=30000, wait_until="networkidle")
        print(f"PChome title: {page.title()}")
        page.screenshot(path="/workspace/pchome.png", full_page=True)
    except Exception as e:
        print(f"PChome failed: {e}")
    
    browser.close()
    print("\nDone checking. Screenshots saved for inspection.")
